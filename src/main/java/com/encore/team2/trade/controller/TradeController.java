package com.encore.team2.trade.controller;

import com.encore.team2.common.exception.ApiException;
import com.encore.team2.common.response.ApiResponse;
import com.encore.team2.trade.service.TradeJobAccepted;
import com.encore.team2.trade.service.TradeJobRequest;
import com.encore.team2.trade.service.TradeJobService;
import com.encore.team2.trade.service.TradeJobView;
import com.encore.team2.trade.service.TradePhotoService;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * 품목분류 질문 API. 승인된 회원인지는 SecurityConfig 에서 확인한다.
 *
 * @since 2027. 01. 01
 */
@RestController
public class TradeController {

    private final TradeJobService service;

    private final TradePhotoService photos;

    public TradeController(TradeJobService service, TradePhotoService photos) {
        this.service = service;
        this.photos = photos;
    }

    /** POST /api/trade/jobs. 질문을 접수하고 작업 ID 를 돌려준다(202). 값이 틀리면 400. */
    @PostMapping("/api/trade/jobs")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public TradeJobAccepted submit(@RequestBody TradeJobRequest request, @AuthenticationPrincipal Jwt jwt) {
        if (!request.isValid()) {
            throw ApiException.invalid();
        }
        return service.submit(request, jwt.getSubject(), requestId());
    }

    /**
     * POST /api/trade/photos. 본문의 JPEG 한 장에서 품명·재질·용도 등을 읽어 돌려준다. 사진은 저장하지 않는다.
     * multipart 는 임시 파일을 만들 수 있어 본문을 그대로 받는다.
     */
    @PostMapping("/api/trade/photos")
    public JsonNode photo(HttpServletRequest request, @AuthenticationPrincipal Jwt jwt) throws IOException {
        String type = request.getContentType();
        if (type == null || !type.startsWith(MediaType.IMAGE_JPEG_VALUE)) {
            throw TradePhotoService.invalidPhoto();
        }
        return photos.analyze(request.getInputStream(), jwt.getSubject(), requestId());
    }

    /** GET /api/trade/jobs/{jobId}. 본인 작업의 상태와 결과 */
    @GetMapping("/api/trade/jobs/{jobId}")
    public TradeJobView job(@PathVariable("jobId") String jobId, @AuthenticationPrincipal Jwt jwt) {
        return service.status(jobId, jwt.getSubject(), requestId());
    }

    /** GET /api/trade/sources. 근거 자료의 출처와 이용 조건 */
    @GetMapping("/api/trade/sources")
    public JsonNode sources(@AuthenticationPrincipal Jwt jwt) {
        return service.sources(jwt.getSubject(), requestId());
    }

    /** AI 서버 로그와 맞출 수 있게 넘기는 요청 ID */
    private static String requestId() {
        return MDC.get(ApiResponse.REQUEST_ID_KEY);
    }
}
