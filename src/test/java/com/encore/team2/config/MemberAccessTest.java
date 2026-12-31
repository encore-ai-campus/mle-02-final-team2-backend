package com.encore.team2.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.encore.team2.auth.mapper.MemberMapper;
import com.encore.team2.auth.service.Member;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** 관리자 API 는 승인된 관리자만 통과하는지 DB 없이 확인한다. 컨트롤러는 db 프로파일에만 있어 통과하면 404 다. */
@SpringBootTest(properties = "app.secret-file=none")
@AutoConfigureMockMvc
class MemberAccessTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private MemberMapper mapper;

    @Test
    void onlyApprovedAdminPasses() throws Exception {
        expect(Member.PENDING, Member.USER, 403, "APPROVAL_PENDING");
        expect(Member.REJECTED, Member.USER, 403, "APPROVAL_REJECTED");
        expect(Member.APPROVED, Member.USER, 403, "FORBIDDEN");
        expect(Member.APPROVED, Member.ADMIN, 404, "NOT_FOUND");
    }

    @Test
    void anonymousIsUnauthorized() throws Exception {
        mvc.perform(get("/api/admin/members")).andExpect(status().isUnauthorized());
    }

    private void expect(String approval, String role, int code, String error) throws Exception {
        when(mapper.selectById("m1")).thenReturn(new Member("m1", "a@example.com", "이름", approval, role));
        mvc.perform(get("/api/admin/members").with(jwt().jwt(token -> token.subject("m1"))))
                .andExpect(status().is(code))
                .andExpect(jsonPath("$.error.code").value(error));
    }
}
