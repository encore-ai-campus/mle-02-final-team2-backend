package com.encore.team2.config;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 자체 토큰의 서명 키와 유효 시간. 발급기와 검증기가 같은 값을 쓴다.
 *
 * @since 2026. 12. 31
 */
@Component
public class JwtProperties {

    public static final String ISSUER = "final-team2-backend";
    public static final String AUDIENCE = "final-team2-web";

    // HS256 은 256비트(32바이트) 이상의 키가 필요하다.
    private static final int MIN_SECRET_BYTES = 32;

    private final byte[] secret;
    private final Duration ttl;

    public JwtProperties(@Value("${app.security.jwt.secret:}") String secret,
            @Value("${app.security.jwt.ttl:1h}") Duration ttl) {
        this.secret = secret.trim().getBytes(StandardCharsets.UTF_8);
        this.ttl = ttl;
    }

    /** 서명 키가 32바이트 이상인지 */
    public boolean isConfigured() {
        return secret.length >= MIN_SECRET_BYTES;
    }

    /** HS256 서명 키 */
    public SecretKey key() {
        return new SecretKeySpec(secret, "HmacSHA256");
    }

    /** 로그인 토큰 유효 시간 */
    public Duration ttl() {
        return ttl;
    }
}
