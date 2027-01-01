package com.encore.team2.auth.controller;

import com.encore.team2.auth.service.AuthService;
import com.encore.team2.auth.service.GoogleTokenVerifier;
import com.encore.team2.auth.service.GoogleUser;
import com.encore.team2.auth.service.Member;
import com.encore.team2.auth.service.TokenIssuer;
import com.encore.team2.common.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 로그인 API. 로그아웃은 서버에 상태가 없으므로 브라우저가 토큰을 버리는 것으로 처리한다.
 *
 * @since 2026. 12. 31
 */
@RestController
@Profile("db")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    // 로그에 남기는 이메일 앞부분 글자 수
    private static final int EMAIL_PREFIX = 3;

    private final GoogleTokenVerifier googleTokenVerifier;
    private final AuthService authService;
    private final TokenIssuer tokenIssuer;

    public AuthController(GoogleTokenVerifier googleTokenVerifier, AuthService authService, TokenIssuer tokenIssuer) {
        this.googleTokenVerifier = googleTokenVerifier;
        this.authService = authService;
        this.tokenIssuer = tokenIssuer;
    }

    /** 구글 ID 토큰 */
    record LoginRequest(String idToken) {
    }

    /** 자체 토큰, 유효 시간(초), 회원 정보 */
    record LoginResponse(String accessToken, long expiresIn, Member member) {
    }

    /** 구글 ID 토큰을 검증하고 자체 토큰을 발급한다. */
    @PostMapping("/api/auth/google")
    public LoginResponse login(@RequestBody LoginRequest request) {
        if (!StringUtils.hasText(request.idToken())) {
            throw ApiException.invalid();
        }
        // 로그에는 토큰을 남기지 않고, 이메일은 앞부분만 남긴다. 요청 ID 는 로그 형식이 붙인다.
        long started = System.nanoTime();
        long verifiedMs = -1;
        String email = "-";
        try {
            // 외부 통신이 있는 토큰 검증은 DB 트랜잭션 밖에서 끝낸다.
            GoogleUser user = googleTokenVerifier.verify(request.idToken());
            verifiedMs = elapsedMs(started);
            email = maskEmail(user.email());
            Member member = authService.syncMember(user);
            LoginResponse response = new LoginResponse(tokenIssuer.issue(member.mbrId()), tokenIssuer.expiresIn(), member);
            log.info("로그인 성공: mbrId={} email={} verifyMs={} totalMs={}", member.mbrId(), email, verifiedMs, elapsedMs(started));
            return response;
        } catch (ApiException e) {
            log.warn("로그인 실패: code={} email={} verifyMs={} totalMs={}", e.getCode(), email, verifiedMs, elapsedMs(started));
            throw e;
        } catch (RuntimeException e) {
            // 예외 문구에는 접속 정보가 섞일 수 있어 종류만 남긴다.
            log.error("로그인 실패: type={} email={} verifyMs={} totalMs={}", e.getClass().getSimpleName(), email, verifiedMs, elapsedMs(started));
            throw e;
        }
    }

    /** started(nanoTime) 부터 지난 밀리초 */
    private static long elapsedMs(long started) {
        return (System.nanoTime() - started) / 1_000_000;
    }

    /** 로그에 남길 이메일. 앞부분 일부만 남기고 *** 를 붙인다. */
    static String maskEmail(String email) {
        if (email == null) {
            return "-";
        }
        int at = email.indexOf('@');
        int local = at < 0 ? email.length() : at;
        // 앞부분이 짧아도 전부 드러나지 않게 절반까지만 남긴다.
        return email.substring(0, Math.min(EMAIL_PREFIX, local / 2)) + "***";
    }

    /** 로그인한 회원 정보 */
    @GetMapping("/api/auth/me")
    public Member me(@AuthenticationPrincipal Jwt jwt) {
        return authService.getMember(jwt.getSubject());
    }
}
