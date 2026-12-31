package com.encore.team2.auth.controller;

import com.encore.team2.auth.service.AuthService;
import com.encore.team2.auth.service.GoogleTokenVerifier;
import com.encore.team2.auth.service.Member;
import com.encore.team2.auth.service.TokenIssuer;
import com.encore.team2.common.exception.ApiException;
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

    private final GoogleTokenVerifier googleTokenVerifier;
    private final AuthService authService;
    private final TokenIssuer tokenIssuer;

    public AuthController(GoogleTokenVerifier googleTokenVerifier, AuthService authService, TokenIssuer tokenIssuer) {
        this.googleTokenVerifier = googleTokenVerifier;
        this.authService = authService;
        this.tokenIssuer = tokenIssuer;
    }

    record LoginRequest(String idToken) {
    }

    record LoginResponse(String accessToken, long expiresIn, Member member) {
    }

    /** 구글 ID 토큰을 검증하고 자체 토큰을 발급한다. */
    @PostMapping("/api/auth/google")
    public LoginResponse login(@RequestBody LoginRequest request) {
        if (!StringUtils.hasText(request.idToken())) {
            throw ApiException.invalid();
        }
        // 외부 통신이 있는 토큰 검증은 DB 트랜잭션 밖에서 끝낸다.
        Member member = authService.syncMember(googleTokenVerifier.verify(request.idToken()));
        return new LoginResponse(tokenIssuer.issue(member.mbrId()), tokenIssuer.expiresIn(), member);
    }

    /** 로그인한 회원 정보 */
    @GetMapping("/api/auth/me")
    public Member me(@AuthenticationPrincipal Jwt jwt) {
        return authService.getMember(jwt.getSubject());
    }
}
