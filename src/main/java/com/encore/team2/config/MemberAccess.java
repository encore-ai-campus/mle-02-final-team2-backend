package com.encore.team2.config;

import com.encore.team2.auth.mapper.MemberMapper;
import com.encore.team2.auth.service.Member;
import java.util.function.Predicate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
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

    private final ObjectProvider<MemberMapper> memberMapper;

    public MemberAccess(ObjectProvider<MemberMapper> memberMapper) {
        this.memberMapper = memberMapper;
    }

    /** 승인된 회원만 */
    public AuthorizationManager<RequestAuthorizationContext> approved() {
        return require(Member::approved);
    }

    /** 승인된 관리자만 */
    public AuthorizationManager<RequestAuthorizationContext> admin() {
        return require(Member::admin);
    }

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
