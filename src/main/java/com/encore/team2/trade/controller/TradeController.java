package com.encore.team2.trade.controller;

import com.encore.team2.common.exception.ApiException;
import com.encore.team2.common.response.ApiResponse;
import com.encore.team2.trade.service.TradeJobAccepted;
import com.encore.team2.trade.service.TradeJobRequest;
import com.encore.team2.trade.service.TradeJobService;
import com.encore.team2.trade.service.TradeJobView;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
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

    public TradeController(TradeJobService service) {
        this.service = service;
    }

    @PostMapping("/api/trade/jobs")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public TradeJobAccepted submit(@RequestBody TradeJobRequest request, @AuthenticationPrincipal Jwt jwt) {
        if (!request.isValid()) {
            throw ApiException.invalid();
        }
        return service.submit(request, jwt.getSubject(), requestId());
    }

    @GetMapping("/api/trade/jobs/{jobId}")
    public TradeJobView job(@PathVariable("jobId") String jobId, @AuthenticationPrincipal Jwt jwt) {
        return service.status(jobId, jwt.getSubject(), requestId());
    }

    @GetMapping("/api/trade/sources")
    public JsonNode sources(@AuthenticationPrincipal Jwt jwt) {
        return service.sources(jwt.getSubject(), requestId());
    }

    private static String requestId() {
        return MDC.get(ApiResponse.REQUEST_ID_KEY);
    }
}
