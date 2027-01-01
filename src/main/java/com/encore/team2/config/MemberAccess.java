package com.encore.team2.config;

import com.encore.team2.admin.mapper.OtpMapper;
import com.encore.team2.auth.mapper.MemberMapper;
import com.encore.team2.auth.service.Member;
import java.time.Instant;
import java.util.function.Predicate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;

/**
 * 승인·관리자 여부를 요청마다 DB 에서 확인한다. 토큰에는 상태를 담지 않으므로 승인·거절이 다음 요청부터 반영된다.
 *
 * @since 2027. 01. 01
 */
@Component
public class MemberAccess {

    /** 거부 사유 코드를 401·403 응답 작성 쪽에 넘기는 요청 속성 */
    static final String DENIED_CODE = "team2.deniedCode";

    /** 토큰에 담는 확인한 OTP 번호 */
    public static final String OTP_NO_CLAIM = "otp_no";
    /** 토큰에 담는 OTP 확인 시각 (epoch 초) */
    public static final String OTP_AT_CLAIM = "otp_at";

    private final ObjectProvider<MemberMapper> memberMapper;
    private final ObjectProvider<OtpMapper> otpMapper;
    private final OtpProperties otp;

    public MemberAccess(ObjectProvider<MemberMapper> memberMapper, ObjectProvider<OtpMapper> otpMapper,
            OtpProperties otp) {
        this.memberMapper = memberMapper;
        this.otpMapper = otpMapper;
        this.otp = otp;
    }

    /** 승인된 회원만 */
    public AuthorizationManager<RequestAuthorizationContext> approved() {
        return require(Member::approved);
    }

    /** 승인된 관리자. OTP 를 등록하고 확인하는 API 에만 쓴다. */
    public AuthorizationManager<RequestAuthorizationContext> adminWithoutOtp() {
        return require(Member::admin);
    }

    /** 승인된 관리자이고 OTP 를 확인한 토큰만. 확인 여부는 요청마다 DB 의 사용 중인 OTP 와 맞춰 본다. */
    public AuthorizationManager<RequestAuthorizationContext> admin() {
        AuthorizationManager<RequestAuthorizationContext> member = adminWithoutOtp();
        return (authentication, context) -> {
            var decision = member.authorize(authentication, context);
            if (decision == null || !decision.isGranted()) {
                return decision;
            }
            Jwt jwt = ((JwtAuthenticationToken) authentication.get()).getToken();
            String denied = null;
            if (!otp.isConfigured()) {
                denied = "OTP_UNAVAILABLE";
            } else {
                Integer active = activeOtpNo(jwt.getSubject());
                if (active == null) {
                    denied = "OTP_SETUP_REQUIRED";
                } else if (!otpVerified(jwt, active)) {
                    denied = "OTP_REQUIRED";
                }
            }
            if (denied != null) {
                context.getRequest().setAttribute(DENIED_CODE, denied);
            }
            return new AuthorizationDecision(denied == null);
        };
    }

    /** 사용 중인 OTP 번호. 없으면 null */
    public Integer activeOtpNo(String mbrId) {
        OtpMapper mapper = otpMapper.getIfAvailable();
        return mapper == null ? null : mapper.selectActiveOtpNo(mbrId);
    }

    /** 토큰이 지금 사용 중인 OTP 로 확인됐고 유효 시간 안인지 */
    public boolean otpVerified(Jwt jwt, Integer activeOtpNo) {
        return activeOtpNo != null
                && jwt.getClaims().get(OTP_NO_CLAIM) instanceof Number no && no.intValue() == activeOtpNo
                && jwt.getClaims().get(OTP_AT_CLAIM) instanceof Number at
                && Instant.ofEpochSecond(at.longValue()).plus(otp.verifiedTtl()).isAfter(Instant.now());
    }

    /** 토큰의 회원을 DB 에서 읽어 rule 을 적용한다. 승인 전·거절 회원이면 사유 코드를 요청에 남긴다. */
    private AuthorizationManager<RequestAuthorizationContext> require(Predicate<Member> rule) {
        return (authentication, context) -> {
            if (!(authentication.get() instanceof JwtAuthenticationToken token)) {
                return new AuthorizationDecision(false);
            }
            MemberMapper mapper = memberMapper.getIfAvailable();
            Member member = mapper == null ? null : mapper.selectById(token.getName());
            boolean allowed = member != null && rule.test(member);
            if (!allowed && member != null && !member.approved()) {
                context.getRequest().setAttribute(DENIED_CODE,
                        Member.REJECTED.equals(member.aprvStatusCd()) ? "APPROVAL_REJECTED" : "APPROVAL_PENDING");
            }
            return new AuthorizationDecision(allowed);
        };
    }
}
