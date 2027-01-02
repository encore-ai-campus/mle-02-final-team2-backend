package com.encore.team2.auth.service;

import com.encore.team2.auth.mapper.MemberMapper;
import com.encore.team2.common.exception.ApiException;
import com.encore.team2.config.AdminProperties;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * 구글 로그인과 회원 조회. 회원 테이블이 필요하므로 DB 프로파일(db)에서만 동작한다.
 *
 * @since 2026. 12. 31
 */
@Service
@Profile("db")
public class AuthService {

    // TCS_MBR.MBR_NM 의 길이 (글자 수)
    private static final int NAME_MAX_LENGTH = 100;

    private final MemberMapper memberMapper;

    private final AdminProperties adminProperties;

    public AuthService(MemberMapper memberMapper, AdminProperties adminProperties) {
        this.memberMapper = memberMapper;
        this.adminProperties = adminProperties;
    }

    /**
     * 구글 sub 로 회원을 찾아 로그인 정보를 갱신하고, 없으면 가입시킨다.
     * 이름이 sync 로 시작해야 쓰기 트랜잭션이 적용된다 (TransactionAspectConfig).
     */
    public Member syncMember(GoogleUser user) {
        String name = truncate(user.name());
        if (memberMapper.updateLogin(user.sub(), user.email(), name) == 0) {
            try {
                memberMapper.insertMember(memberMapper.selectNewMbrId(), user.sub(), user.email(), name);
            } catch (DuplicateKeyException e) {
                // 같은 계정의 첫 로그인이 동시에 들어온 경우. 먼저 가입된 행을 갱신한다.
                if (memberMapper.updateLogin(user.sub(), user.email(), name) == 0) {
                    throw e;
                }
            }
        }
        Member member = memberMapper.selectBySub(user.sub());
        // 이메일은 구글이 확인한 값만 여기까지 온다 (GoogleTokenVerifier).
        if (adminProperties.contains(user.email())) {
            memberMapper.updateAdmin(member.mbrId());
        } else {
            memberMapper.updateNotAdmin(member.mbrId());
        }
        // 같은 트랜잭션에서 권한 매핑에도 기록한다. 로그인할 때마다 맞추므로 빠진 행은 다시 채워진다.
        memberMapper.mergeRoles(member.mbrId());
        // 권한은 매핑에서 읽으므로 기록한 뒤에 다시 조회한다.
        return memberMapper.selectById(member.mbrId());
    }

    /** 토큰의 회원 ID 로 회원을 조회한다. */
    public Member getMember(String mbrId) {
        Member member = memberMapper.selectById(mbrId);
        if (member == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "로그인이 필요합니다.");
        }
        return member;
    }

    // 이모지처럼 두 칸을 쓰는 문자가 잘리지 않게 코드 포인트 기준으로 자른다.
    private static String truncate(String name) {
        if (name == null || name.codePointCount(0, name.length()) <= NAME_MAX_LENGTH) {
            return name;
        }
        return name.substring(0, name.offsetByCodePoints(0, NAME_MAX_LENGTH));
    }
}
