package com.encore.team2.auth.controller;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.encore.team2.auth.service.AuthService;
import com.encore.team2.auth.service.GoogleTokenVerifier;
import com.encore.team2.auth.service.GoogleUser;
import com.encore.team2.auth.service.Member;
import com.encore.team2.auth.service.TokenIssuer;
import com.encore.team2.common.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** 로그인 로그에 토큰과 이메일 전체가 남지 않는지 확인한다. */
@ExtendWith(OutputCaptureExtension.class)
class LoginLogTest {

    private final GoogleTokenVerifier verifier = mock(GoogleTokenVerifier.class);
    private final AuthService service = mock(AuthService.class);
    private final TokenIssuer issuer = mock(TokenIssuer.class);
    private final AuthController controller = new AuthController(verifier, service, issuer);
    private final GoogleUser user = new GoogleUser("sub-1", "someone@example.com", "이름");

    @Test
    void successLogHidesTokenAndEmail(CapturedOutput output) {
        when(verifier.verify("google-secret-token")).thenReturn(user);
        when(service.syncMember(user)).thenReturn(new Member("20261231_000001", "someone@example.com", "이름", Member.APPROVED, Member.USER));
        when(issuer.issue("20261231_000001")).thenReturn("issued-secret-token");

        controller.login(new AuthController.LoginRequest("google-secret-token"));

        assertTrue(output.getAll().contains("로그인 성공: mbrId=20261231_000001 email=som***"));
        assertNothingSecret(output);
    }

    @Test
    void failureLogKeepsCodeOnly(CapturedOutput output) {
        when(verifier.verify("google-secret-token")).thenReturn(user);
        when(service.syncMember(user)).thenThrow(new IllegalStateException("db-address-secret"));

        assertThrows(IllegalStateException.class,
                () -> controller.login(new AuthController.LoginRequest("google-secret-token")));
        assertTrue(output.getAll().contains("로그인 실패: type=IllegalStateException email=som***"));
        assertNothingSecret(output);

        when(verifier.verify("bad")).thenThrow(ApiException.forbidden());
        assertThrows(ApiException.class, () -> controller.login(new AuthController.LoginRequest("bad")));
        assertTrue(output.getAll().contains("로그인 실패: code="));
    }

    private static void assertNothingSecret(CapturedOutput output) {
        String all = output.getAll();
        assertFalse(all.contains("secret"));
        assertFalse(all.contains("someone@"));
    }
}
