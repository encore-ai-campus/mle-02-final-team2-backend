package com.encore.team2.auth.service;

import com.encore.team2.common.exception.ApiException;
import com.encore.team2.config.JwtProperties;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

/**
 * 이 서버의 인증 토큰(HS256 JWT)을 발급한다. sub 에는 회원 ID 를 담고 개인정보는 넣지 않는다.
 *
 * @since 2026. 12. 31
 */
@Component
public class TokenIssuer {

    private final JwtProperties properties;

    public TokenIssuer(JwtProperties properties) {
        this.properties = properties;
    }

    /** 유효 시간(초) */
    public long expiresIn() {
        return properties.ttl().toSeconds();
    }

    public String issue(String mbrId) {
        if (!properties.isConfigured()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "로그인을 처리할 수 없습니다.");
        }
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(JwtProperties.ISSUER)
                .audience(java.util.List.of(JwtProperties.AUDIENCE))
                .subject(mbrId)
                .issuedAt(now)
                .expiresAt(now.plus(properties.ttl()))
                .build();
        return new NimbusJwtEncoder(new ImmutableSecret<>(properties.key()))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
