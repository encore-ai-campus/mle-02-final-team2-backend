package com.encore.team2.board.service;

import com.encore.team2.common.exception.ApiException;
import com.encore.team2.config.StorageProperties;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * 첨부 파일을 Object Storage 에 올리고 읽는다. DB 트랜잭션이 걸리지 않게 이름을 *Service 로 하지 않는다.
 * 사전 인증 요청 주소는 비밀값이라 예외 메시지와 로그에 남기지 않는다.
 *
 * @since 2027. 01. 02
 */
@Component
public class BoardStorage {

    private static final Logger log = LoggerFactory.getLogger(BoardStorage.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(60);

    private final StorageProperties properties;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public BoardStorage(StorageProperties properties) {
        this.properties = properties;
    }

    /** key 로 length 바이트를 올린다. 파일을 메모리에 모으지 않고 흘려보낸다. */
    public void put(String key, InputStream body, long length) {
        HttpRequest request = request(key)
                .PUT(HttpRequest.BodyPublishers.fromPublisher(
                        HttpRequest.BodyPublishers.ofInputStream(() -> body), length))
                .build();
        HttpResponse<Void> response = send(request, HttpResponse.BodyHandlers.discarding());
        if (response.statusCode() != 200) {
            throw failed("put " + response.statusCode());
        }
    }

    /** key 의 내용. 읽는 쪽이 닫는다. */
    public InputStream get(String key) {
        HttpResponse<InputStream> response = send(request(key).GET().build(), HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() != 200) {
            close(response.body());
            throw response.statusCode() == 404 ? ApiException.notFound() : failed("get " + response.statusCode());
        }
        return response.body();
    }

    /** 설정이 없으면 첨부 기능만 막는다. */
    public void requireEnabled() {
        if (!properties.enabled()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "STORAGE_UNAVAILABLE", "첨부 기능을 아직 쓸 수 없습니다.");
        }
    }

    private HttpRequest.Builder request(String key) {
        requireEnabled();
        return HttpRequest.newBuilder(URI.create(properties.parUrl() + key)).timeout(TIMEOUT);
    }

    private <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> handler) {
        try {
            return client.send(request, handler);
        } catch (IOException e) {
            throw failed(e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw failed("interrupted");
        }
    }

    private static ApiException failed(String reason) {
        log.warn("첨부 저장소 요청 실패: {}", reason);
        return new ApiException(HttpStatus.BAD_GATEWAY, "STORAGE_ERROR", "파일 저장소와 통신하지 못했습니다. 잠시 뒤 다시 시도하세요.");
    }

    private static void close(InputStream body) {
        try {
            body.close();
        } catch (IOException e) {
            // 실패 응답의 본문은 버리는 것이라 닫지 못해도 처리할 것이 없다.
        }
    }
}
