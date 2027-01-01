package com.encore.team2.trade.service;

import com.encore.team2.common.exception.ApiException;
import com.encore.team2.config.FastApiProperties;
import java.io.IOException;
import java.net.ConnectException;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * AI 서버(FastAPI) 내부 API 호출. 내부 토큰은 여기에서만 붙이고, 실패는 화면에 보여 줄 오류로 바꾼다.
 * 주소와 토큰, 질문 내용은 로그에 남기지 않는다.
 *
 * @since 2027. 01. 01
 */
@Component
public class FastApiClient {

    private static final Logger log = LoggerFactory.getLogger(FastApiClient.class);

    private final FastApiProperties properties;
    private final ObjectMapper objectMapper;
    // 사진 읽기는 모델 호출이 끝날 때까지 기다리므로 읽기 제한을 따로 둔다.
    private static final Duration PHOTO_READ_TIMEOUT = Duration.ofSeconds(30);

    private final RestClient restClient;
    private final RestClient photoClient;

    public FastApiClient(FastApiProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restClient = restClient(properties, properties.readTimeout());
        this.photoClient = restClient(properties, PHOTO_READ_TIMEOUT);
    }

    private static RestClient restClient(FastApiProperties properties, Duration readTimeout) {
        // HTTP/2 로 올리자는 요청을 uvicorn 이 처리하지 못해 본문이 빠질 수 있어 HTTP/1.1 로 고정한다.
        // 리다이렉트를 따라가면 내부 토큰이 다른 주소로 갈 수 있어 따라가지 않는다.
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(properties.connectTimeout())
                .build());
        factory.setReadTimeout(readTimeout);
        return RestClient.builder()
                .requestFactory(factory)
                .baseUrl(properties.baseUrl().toString())
                .build();
    }

    /** AI 서버를 부르고 공통 응답의 data 를 돌려준다. 실패하면 {@link ApiException} 을 던진다. */
    public JsonNode call(HttpMethod method, String path, String memberId, String requestId, Object body,
            Object... pathValues) {
        return exchange(restClient, method, path, memberId, requestId, body, MediaType.APPLICATION_JSON, pathValues);
    }

    /** JPEG 한 장을 사진 읽기 API 에 넘긴다. 실패는 {@link #call} 과 같다. */
    JsonNode sendPhoto(String memberId, String requestId, byte[] photo) {
        return exchange(photoClient, HttpMethod.POST, "/internal/v1/trade/photos", memberId, requestId, photo,
                MediaType.IMAGE_JPEG);
    }

    private JsonNode exchange(RestClient target, HttpMethod method, String path, String memberId, String requestId,
            Object body, MediaType type, Object... pathValues) {
        if (!properties.hasToken()) {
            log.error("AI 서버 내부 토큰이 설정되지 않았습니다. app.fastapi.internal-token 을 설정하세요.");
            throw unavailable();
        }
        try {
            RestClient.RequestBodySpec request = target.method(method)
                    .uri(path, pathValues)
                    .header("X-Internal-Token", properties.internalToken())
                    .header("X-Member-Id", memberId)
                    .header("X-Request-Id", requestId == null ? "" : requestId);
            if (body != null) {
                request.contentType(type).body(body);
            }
            return request.exchange((req, res) ->
                    read(res.getStatusCode().value(), res.getBody().readAllBytes()));
        } catch (ResourceAccessException e) {
            log.warn("AI 서버 연결 실패: {}", e.getMostSpecificCause().getClass().getSimpleName());
            throw isReadTimeout(e)
                    ? new ApiException(HttpStatus.GATEWAY_TIMEOUT, "AI_SERVER_TIMEOUT",
                            "질문 서버의 응답이 늦습니다. 잠시 뒤 다시 시도해 주세요.")
                    : offline();
        }
    }

    /** 2xx 이고 data 가 있으면 data, 아니면 오류 코드에 맞는 예외 */
    private JsonNode read(int status, byte[] bytes) throws IOException {
        JsonNode body = parse(bytes);
        if (status >= 200 && status < 300 && body != null && body.path("data").isContainer()) {
            return body.path("data");
        }
        String code = body == null ? "" : body.path("error").path("code").asString("");
        throw failure(status, code);
    }

    /** JSON 이 아니면 null */
    private JsonNode parse(byte[] bytes) {
        try {
            return objectMapper.readTree(bytes);
        } catch (JacksonException e) {
            // 터널이나 프록시의 오류 화면은 JSON 이 아니다.
            return null;
        }
    }

    /** AI 서버의 상태·오류 코드를 화면에 줄 예외로 바꾼다. */
    private ApiException failure(int status, String code) {
        // 401 을 그대로 넘기면 화면이 로그인이 풀린 것으로 처리하므로 바꾼다.
        if (status == 401 || status == 403) {
            log.error("AI 서버가 내부 토큰을 거절했습니다. 두 서버의 토큰이 같은지 확인하세요.");
            return unavailable();
        }
        switch (code) {
            case "BUSY":
                return new ApiException(HttpStatus.TOO_MANY_REQUESTS, code,
                        "처리 중인 질문이 많습니다. 잠시 뒤 다시 시도해 주세요.");
            case "JOB_NOT_FOUND":
                return jobNotFound();
            case "PREVIOUS_JOB_NOT_FOUND":
                return previousJobNotFound();
            case "INVALID_SELECTION":
                return new ApiException(HttpStatus.BAD_REQUEST, code, "고를 수 없는 번호입니다.");
            case "INVALID_REQUEST":
                return ApiException.invalid();
            case "INVALID_PHOTO":
                return TradePhotoService.invalidPhoto();
            case "PHOTO_TOO_LARGE":
                return new ApiException(HttpStatus.CONTENT_TOO_LARGE, code, "사진이 너무 큽니다.");
            case "LLM_UNAVAILABLE":
                return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, code,
                        "지금 답변 서버를 쓸 수 없습니다. 잠시 뒤 다시 시도해 주세요.");
            case "SOURCES_UNAVAILABLE":
                return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, code, "출처 정보를 지금 읽을 수 없습니다.");
            default:
                log.warn("AI 서버 오류 응답: status={}", status);
                // 코드가 없는 5xx 는 AI 서버에 닿지 못했다는 터널의 응답이다.
                return status >= 500 && code.isEmpty() ? offline()
                        : new ApiException(HttpStatus.BAD_GATEWAY, "AI_SERVER_ERROR", "질문을 처리하지 못했습니다.");
        }
    }

    /** 응답 대기 시간이 지난 것인지. 연결 실패와 구분한다. */
    private static boolean isReadTimeout(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            // 연결 자체가 안 되는 것은 서버가 꺼진 것으로 본다.
            if (cause instanceof HttpConnectTimeoutException || cause instanceof ConnectException) {
                return false;
            }
            if (cause instanceof HttpTimeoutException || cause instanceof TimeoutException) {
                return true;
            }
        }
        return false;
    }

    /** 없거나 남의 작업 (404) */
    static ApiException jobNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "JOB_NOT_FOUND", "질문 작업을 찾을 수 없습니다. 다시 질문해 주세요.");
    }

    /** 이어 갈 앞 작업이 없음 (404) */
    static ApiException previousJobNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "PREVIOUS_JOB_NOT_FOUND",
                "이어서 답할 앞 질문이 없습니다. 처음부터 다시 질문해 주세요.");
    }

    /** AI 서버에 닿지 않음 (503) */
    private static ApiException offline() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI_SERVER_OFFLINE",
                "질문 서버가 잠시 꺼져 있습니다. 잠시 뒤 다시 시도해 주세요.");
    }

    /** 설정 문제로 질문 기능을 쓸 수 없음 (503) */
    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI_SERVER_UNAVAILABLE", "질문 기능을 지금 쓸 수 없습니다.");
    }
}
