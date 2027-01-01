package com.encore.team2.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.encore.team2.auth.service.TokenIssuer;
import com.encore.team2.config.JwtProperties;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;

/** 자체 토큰이 인증 필터를 통과하는 조건을 확인한다. */
@SpringBootTest(properties = {"app.secret-file=none", "app.security.jwt.secret=" + TokenTest.SECRET})
@AutoConfigureMockMvc
class TokenTest {

    static final String SECRET = "test-only-secret-0123456789-abcdefghij";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TokenIssuer issuer;

    @Test
    void issuedTokenIsAccepted() throws Exception {
        // 등록하지 않은 경로는 인증에 성공하면 403, 실패하면 401 이다.
        expect(issuer.issue("20261231_000001"), 403);
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        // 발급기는 지난 만료 시각을 만들 수 없으므로 같은 키로 직접 서명한다.
        Instant past = Instant.now().minus(Duration.ofHours(2));
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(JwtProperties.ISSUER)
                .audience(List.of(JwtProperties.AUDIENCE)).subject("20261231_000001")
                .issuedAt(past).expiresAt(past.plus(Duration.ofHours(1))).build();
        JwtProperties properties = new JwtProperties(SECRET, Duration.ofHours(1));
        expect(new NimbusJwtEncoder(new ImmutableSecret<>(properties.key()))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue(), 401);
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() throws Exception {
        String other = "another-secret-0123456789-abcdefghijklmn";
        expect(new TokenIssuer(new JwtProperties(other, Duration.ofHours(1)),
                new com.encore.team2.config.OtpProperties("", Duration.ofHours(4))).issue("20261231_000001"), 401);
    }

    private void expect(String token, int code) throws Exception {
        mvc.perform(get("/api/unknown").header("Authorization", "Bearer " + token)).andExpect(status().is(code));
    }
}
