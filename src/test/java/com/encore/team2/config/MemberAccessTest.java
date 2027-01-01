package com.encore.team2.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.encore.team2.admin.mapper.OtpMapper;
import com.encore.team2.auth.mapper.MemberMapper;
import com.encore.team2.auth.service.Member;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** 관리자 API 는 승인된 관리자만 통과하는지 DB 없이 확인한다. 컨트롤러는 db 프로파일에만 있어 통과하면 404 다. */
@SpringBootTest(properties = { "app.secret-file=none",
        "app.security.otp.enc-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=" })
@AutoConfigureMockMvc
class MemberAccessTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private MemberMapper mapper;

    @MockitoBean
    private OtpMapper otpMapper;

    @Test
    void adminNeedsOtpVerifiedToken() throws Exception {
        when(mapper.selectById("m1")).thenReturn(new Member("m1", "a@example.com", "이름", Member.APPROVED, Member.ADMIN));
        long now = Instant.now().getEpochSecond();

        // 등록한 OTP 가 없으면 등록부터 (Mockito 기본값은 0 이라 null 을 지정한다)
        when(otpMapper.selectActiveOtpNo("m1")).thenReturn(null);
        request(1, now).andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("OTP_SETUP_REQUIRED"));

        when(otpMapper.selectActiveOtpNo("m1")).thenReturn(2);
        request(1, now).andExpect(jsonPath("$.error.code").value("OTP_REQUIRED"));
        request(2, now - 5 * 3600).andExpect(jsonPath("$.error.code").value("OTP_REQUIRED"));
        // 통과하면 DB 프로파일이 아니라 컨트롤러가 없어 404
        request(2, now).andExpect(status().isNotFound());
    }

    private ResultActions request(int otpNo, long otpAt) throws Exception {
        return mvc.perform(get("/api/admin/members")
                .with(jwt().jwt(token -> token.subject("m1").claim("otp_no", otpNo).claim("otp_at", otpAt))));
    }

    @Test
    void onlyApprovedAdminPasses() throws Exception {
        expect(Member.PENDING, Member.USER, 403, "APPROVAL_PENDING");
        expect(Member.REJECTED, Member.USER, 403, "APPROVAL_REJECTED");
        expect(Member.APPROVED, Member.USER, 403, "FORBIDDEN");
        expect(Member.APPROVED, Member.ADMIN, 403, "OTP_SETUP_REQUIRED");
    }

    @Test
    void anonymousIsUnauthorized() throws Exception {
        mvc.perform(get("/api/admin/members")).andExpect(status().isUnauthorized());
    }

    private void expect(String approval, String role, int code, String error) throws Exception {
        when(mapper.selectById("m1")).thenReturn(new Member("m1", "a@example.com", "이름", approval, role));
        when(otpMapper.selectActiveOtpNo("m1")).thenReturn(null);
        mvc.perform(get("/api/admin/members").with(jwt().jwt(token -> token.subject("m1"))))
                .andExpect(status().is(code))
                .andExpect(jsonPath("$.error.code").value(error));
    }
}
