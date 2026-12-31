package com.encore.team2.auth;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.encore.team2.auth.service.GoogleTokenVerifier;
import com.encore.team2.auth.service.GoogleUser;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * 실제 Oracle 에서 가입 → 재로그인 → 내 정보 조회를 확인한다. 끝나면 롤백한다 (시퀀스 번호는 소모된다).
 * TEAM2_DB_TEST=true 와 SPRING_DATASOURCE_* 환경 변수가 있을 때만 실행한다. 구글 검증만 대신한다.
 */
@EnabledIfEnvironmentVariable(named = "TEAM2_DB_TEST", matches = "true")
@SpringBootTest(properties = {"app.secret-file=none", "app.security.jwt.secret=" + TokenTest.SECRET,
        "app.admin.emails=db-test-admin@example.com"})
@ActiveProfiles("db")
@AutoConfigureMockMvc
@Transactional
class LoginDbTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private GoogleTokenVerifier googleTokenVerifier;

    @Test
    void firstLoginRegistersAndSecondLoginReusesMember() throws Exception {
        when(googleTokenVerifier.verify("first")).thenReturn(new GoogleUser("db-test-sub", "a@example.com", null));
        when(googleTokenVerifier.verify("second")).thenReturn(new GoogleUser("db-test-sub", "b@example.com", "이름"));

        String first = login("first");
        String mbrId = JsonPath.read(first, "$.data.member.mbrId");
        String second = login("second");

        String token = JsonPath.read(second, "$.data.accessToken");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mbrId").value(mbrId))
                .andExpect(jsonPath("$.data.eml").value("b@example.com"))
                .andExpect(jsonPath("$.data.mbrNm").value("이름"));
    }

    @Test
    void newMemberWaitsUntilAdminApproves() throws Exception {
        when(googleTokenVerifier.verify("admin"))
                .thenReturn(new GoogleUser("db-test-admin", "db-test-admin@example.com", "관리자"));
        when(googleTokenVerifier.verify("user"))
                .thenReturn(new GoogleUser("db-test-user", "c@example.com", "회원"));
        String admin = login("admin");
        String user = login("user");
        String adminToken = "Bearer " + JsonPath.<String>read(admin, "$.data.accessToken");
        String userToken = "Bearer " + JsonPath.<String>read(user, "$.data.accessToken");
        String userId = JsonPath.read(user, "$.data.member.mbrId");

        mvc.perform(get("/api/admin/members").header("Authorization", userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("APPROVAL_PENDING"));
        mvc.perform(get("/api/admin/members?status=PENDING").header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.mbrId=='" + userId + "')].createDate").isNotEmpty());
        mvc.perform(post("/api/admin/members/" + userId + "/approve").header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.aprvStatusCd").value("APPROVED"));
        mvc.perform(get("/api/admin/members").header("Authorization", userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        mvc.perform(post("/api/admin/members/" + userId + "/reject").header("Authorization", adminToken))
                .andExpect(jsonPath("$.data.aprvStatusCd").value("REJECTED"));
    }

    private String login(String idToken) throws Exception {
        return mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"" + idToken + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }
}
