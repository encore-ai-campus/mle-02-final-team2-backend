package com.encore.team2.auth.service;

import com.encore.team2.common.exception.ApiException;
import com.encore.team2.config.JwtProperties;
import com.encore.team2.config.MemberAccess;
import com.encore.team2.config.OtpProperties;
import java.time.Duration;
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
    private final OtpProperties otpProperties;

    public TokenIssuer(JwtProperties properties, OtpProperties otpProperties) {
        this.properties = properties;
        this.otpProperties = otpProperties;
    }

    /** 유효 시간(초) */
    public long expiresIn() {
        return properties.ttl().toSeconds();
    }

    /** 로그인 토큰을 발급한다. */
    public String issue(String mbrId) {
        return encode(builder(mbrId, Instant.now(), properties.ttl()));
    }

    /** OTP 를 확인한 관리자 토큰. 확인한 OTP 번호와 시각을 담고 유효 시간이 더 길다. */
    public String issueVerified(String mbrId, int otpNo) {
        Instant now = Instant.now();
        return encode(builder(mbrId, now, otpProperties.verifiedTtl())
                .claim(MemberAccess.OTP_NO_CLAIM, otpNo)
                .claim(MemberAccess.OTP_AT_CLAIM, now.getEpochSecond()));
    }

    /** 두 토큰이 공통으로 담는 값 */
    private JwtClaimsSet.Builder builder(String mbrId, Instant now, Duration ttl) {
        return JwtClaimsSet.builder()
                .issuer(JwtProperties.ISSUER)
                .audience(java.util.List.of(JwtProperties.AUDIENCE))
                .subject(mbrId)
                .issuedAt(now)
                .expiresAt(now.plus(ttl));
    }

    /** 서명한 토큰 문자열. 서명 키가 없으면 503. */
    private String encode(JwtClaimsSet.Builder claims) {
        if (!properties.isConfigured()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "로그인을 처리할 수 없습니다.");
        }
        return new NimbusJwtEncoder(new ImmutableSecret<>(properties.key()))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims.build()))
                .getTokenValue();
    }
}
