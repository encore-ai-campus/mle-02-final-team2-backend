package com.encore.team2.admin.service;

import com.encore.team2.auth.mapper.MemberMapper;
import com.encore.team2.auth.service.Member;
import com.encore.team2.common.exception.ApiException;
import java.util.List;
import java.util.Set;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * 관리자의 회원 목록 조회와 승인·거절.
 *
 * @since 2027. 01. 01
 */
@Service
@Profile("db")
public class AdminMemberService {

    // 목록 조회에서 받는 상태 값
    private static final Set<String> STATUSES = Set.of(Member.PENDING, Member.APPROVED, Member.REJECTED);

    private final MemberMapper memberMapper;

    public AdminMemberService(MemberMapper memberMapper) {
        this.memberMapper = memberMapper;
    }

    /** status 가 없으면 전체 */
    public List<MemberSummary> selectMembers(String status) {
        if (status != null && !STATUSES.contains(status)) {
            throw ApiException.invalid();
        }
        return memberMapper.selectList(status);
    }

    /** 승인 또는 거절. 관리자 계정은 설정이 기준이므로 여기서 바꾸지 않는다. */
    public Member updateApproval(String mbrId, String status, String adminMbrId) {
        Member target = memberMapper.selectById(mbrId);
        if (target == null) {
            throw ApiException.notFound();
        }
        if (Member.ADMIN.equals(target.roleCd())) {
            throw ApiException.conflict();
        }
        memberMapper.updateApproval(mbrId, status, adminMbrId);
        return memberMapper.selectById(mbrId);
    }
}
