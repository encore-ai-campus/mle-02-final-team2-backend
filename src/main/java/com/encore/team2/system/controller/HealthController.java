package com.encore.team2.system.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 서버 상태 확인 API. DB 를 조회하지 않는다.
 *
 * @since 2026. 12. 30
 */
@RestController
public class HealthController {

    /** GET /api/health. 배포 확인에 쓴다. */
    @GetMapping("/api/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
