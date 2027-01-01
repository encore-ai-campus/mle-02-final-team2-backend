package com.encore.team2.admin.controller;

import com.encore.team2.admin.otp.Totp;
import com.encore.team2.admin.service.AdminOtpService;
import com.encore.team2.admin.service.AdminOtpService.Verification;
import com.encore.team2.auth.service.AuthService;
import com.encore.team2.auth.service.Member;
import com.encore.team2.auth.service.TokenIssuer;
import com.encore.team2.common.exception.ApiException;
import com.encore.team2.config.MemberAccess;
import com.encore.team2.config.OtpProperties;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 관리자 OTP API. 승인된 관리자인지는 SecurityConfig 에서 확인한다. 코드와 비밀키는 로그에 남기지 않는다.
 *
 * @since 2027. 01. 01
 */
@RestController
@Profile("db")
public class AdminOtpController {

    private static final Logger log = LoggerFactory.getLogger(AdminOtpController.class);
    private static final String ISSUER = "MLE2-Team2";

    private final AdminOtpService service;
    private final AuthService authService;
    private final TokenIssuer tokenIssuer;
    private final MemberAccess members;
    private final OtpProperties properties;

    public AdminOtpController(AdminOtpService service, AuthService authService, TokenIssuer tokenIssuer,
            MemberAccess members, OtpProperties properties) {
        this.service = service;
        this.authService = authService;
        this.tokenIssuer = tokenIssuer;
        this.members = members;
        this.properties = properties;
    }

    /** OTP 6자리 또는 복구 코드 */
    record CodeRequest(String code) {
    }

    /** registered: 사용 중인 OTP 가 있는지, verified: 지금 토큰이 그 OTP 로 확인됐는지 */
    record StatusResponse(boolean registered, boolean verified) {
    }

    /** 인증 앱에 넣을 Base32 비밀키와 QR 로 만들 otpauth 주소 */
    record SetupResponse(String secret, String otpauthUri) {
    }

    /** OTP 를 확인한 새 토큰. recoveryCodes 는 등록할 때만 채우고 다시 보여 주지 않는다. */
    record TokenResponse(String accessToken, long expiresIn, Member member, List<String> recoveryCodes,
            int recoveryRemaining) {
    }

    /** GET /api/admin/otp. OTP 등록·확인 여부를 돌려준다. */
    @GetMapping("/api/admin/otp")
    public StatusResponse status(@AuthenticationPrincipal Jwt jwt) {
        requireKey();
        Integer active = members.activeOtpNo(jwt.getSubject());
        return new StatusResponse(active != null, members.otpVerified(jwt, active));
    }

    /** POST /api/admin/otp/setup. 등록을 시작하고 비밀키를 돌려준다. 이미 등록했으면 409. */
    @PostMapping("/api/admin/otp/setup")
    public SetupResponse setup(@AuthenticationPrincipal Jwt jwt) {
        requireKey();
        String secret = Totp.base32(service.insertSetup(jwt.getSubject()));
        String account = authService.getMember(jwt.getSubject()).eml();
        String uri = "otpauth://totp/" + encode(ISSUER) + ":" + encode(account)
                + "?secret=" + secret + "&issuer=" + encode(ISSUER);
        return new SetupResponse(secret, uri);
    }

    /** POST /api/admin/otp/confirm. 첫 코드를 확인해 등록을 마친다. */
    @PostMapping("/api/admin/otp/confirm")
    public TokenResponse confirm(@RequestBody CodeRequest request, @AuthenticationPrincipal Jwt jwt) {
        requireKey();
        String code = code(request);
        return token(jwt.getSubject(), service.updateConfirm(jwt.getSubject(), code), "OTP 등록");
    }

    /** POST /api/admin/otp/verify. 코드를 확인하고 OTP 확인 토큰을 발급한다. */
    @PostMapping("/api/admin/otp/verify")
    public TokenResponse verify(@RequestBody CodeRequest request, @AuthenticationPrincipal Jwt jwt) {
        requireKey();
        String code = code(request);
        return token(jwt.getSubject(), service.updateVerify(jwt.getSubject(), code), "OTP 확인");
    }

    /** 확인 결과를 응답으로 바꾼다. 틀리면 400 OTP_INVALID, 잠기면 429 OTP_LOCKED. */
    private TokenResponse token(String mbrId, Verification result, String action) {
        switch (result.outcome()) {
            case INVALID -> {
                log.warn("{} 실패: mbrId={}", action, mbrId);
                throw new ApiException(HttpStatus.BAD_REQUEST, "OTP_INVALID", "코드가 맞지 않습니다.");
            }
            case LOCKED -> {
                log.warn("{} 잠금: mbrId={}", action, mbrId);
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "OTP_LOCKED",
                        "여러 번 틀려 잠겼습니다. 5분 뒤 다시 시도해 주세요.");
            }
            default -> log.info("{} 성공: mbrId={}", action, mbrId);
        }
        return new TokenResponse(tokenIssuer.issueVerified(mbrId, result.otpNo()),
                properties.verifiedTtl().toSeconds(), authService.getMember(mbrId), result.recoveryCodes(),
                result.recoveryRemaining());
    }

    /** 입력 코드의 앞뒤 공백을 없앤다. 비었거나 20자를 넘으면 400. */
    private static String code(CodeRequest request) {
        if (!StringUtils.hasText(request.code()) || request.code().length() > 20) {
            throw ApiException.invalid();
        }
        return request.code().trim();
    }

    /** 암호화 키가 없으면 503. 키 없이 비밀키를 만들거나 풀지 않는다. */
    private void requireKey() {
        if (!properties.isConfigured()) {
            log.error("OTP 암호화 키가 설정되지 않았습니다. app.security.otp.enc-key 를 설정하세요.");
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "OTP_UNAVAILABLE", "OTP 를 지금 쓸 수 없습니다.");
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
