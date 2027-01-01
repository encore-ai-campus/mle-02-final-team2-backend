package com.encore.team2.admin.controller;

import com.encore.team2.admin.service.AdminMemberService;
import com.encore.team2.admin.service.MemberSummary;
import com.encore.team2.auth.service.Member;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 관리자 회원 관리 API. 관리자 여부는 SecurityConfig 에서 확인한다.
 *
 * @since 2027. 01. 01
 */
@RestController
@Profile("db")
public class AdminMemberController {

    private final AdminMemberService service;

    public AdminMemberController(AdminMemberService service) {
        this.service = service;
    }

    /** GET /api/admin/members. 회원 목록을 돌려준다. OTP 를 확인한 관리자만 부른다. */
    @GetMapping("/api/admin/members")
    public List<MemberSummary> members(@RequestParam(name = "status", required = false) String status) {
        return service.selectMembers(status);
    }

    /** POST /api/admin/members/{mbrId}/approve. 회원을 승인하고 바뀐 회원을 돌려준다. */
    @PostMapping("/api/admin/members/{mbrId}/approve")
    public Member approve(@PathVariable("mbrId") String mbrId, @AuthenticationPrincipal Jwt jwt) {
        return service.updateApproval(mbrId, Member.APPROVED, jwt.getSubject());
    }

    /** POST /api/admin/members/{mbrId}/reject. 회원을 거절하고 바뀐 회원을 돌려준다. */
    @PostMapping("/api/admin/members/{mbrId}/reject")
    public Member reject(@PathVariable("mbrId") String mbrId, @AuthenticationPrincipal Jwt jwt) {
        return service.updateApproval(mbrId, Member.REJECTED, jwt.getSubject());
    }
}
