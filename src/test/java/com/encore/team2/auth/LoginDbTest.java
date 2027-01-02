package com.encore.team2.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.encore.team2.admin.otp.TestOtpCodes;
import com.encore.team2.auth.service.GoogleTokenVerifier;
import com.encore.team2.auth.service.GoogleUser;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * 실제 Oracle 에서 가입 → 재로그인 → 내 정보 조회, 관리자 OTP 등록·확인 → 승인·거절을 확인한다. 끝나면 롤백한다 (시퀀스 번호는 소모된다).
 * TEAM2_DB_TEST=true 와 SPRING_DATASOURCE_* 환경 변수가 있을 때만 실행한다. 구글 검증만 대신한다.
 */
@EnabledIfEnvironmentVariable(named = "TEAM2_DB_TEST", matches = "true")
@SpringBootTest(properties = {"app.secret-file=none", "app.security.jwt.secret=" + TokenTest.SECRET,
        "app.admin.emails=db-test-admin@example.com",
        // 테스트 전용 OTP 암호화 키(0 바이트 32개). 이 키로 만든 행은 롤백한다.
        "app.security.otp.enc-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="})
@ActiveProfiles("db")
@AutoConfigureMockMvc
@Transactional
class LoginDbTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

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
        // 권한 매핑에도 함께 기록된다.
        assertEquals("ROLE_ADMIN,ROLE_USER", activeRoles(JsonPath.read(admin, "$.data.member.mbrId")));
        assertEquals("ROLE_USER", activeRoles(userId));

        mvc.perform(get("/api/admin/members").header("Authorization", userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("APPROVAL_PENDING"));
        mvc.perform(get("/api/menus").header("Authorization", userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("APPROVAL_PENDING"));
        // 메뉴는 권한에 따라 다르다. 하위 메뉴는 상위 메뉴 다음에 온다.
        assertEquals(List.of("MAIN", "ADMIN", "ADMIN_MEMBER"), menuIds(adminToken));
        // 관리자도 OTP 를 등록하고 확인한 토큰이 있어야 회원 관리를 할 수 있다.
        mvc.perform(get("/api/admin/members").header("Authorization", adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("OTP_SETUP_REQUIRED"));
        String verifiedToken = registerAndVerifyOtp(adminToken);

        mvc.perform(get("/api/admin/members?status=PENDING").header("Authorization", verifiedToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.mbrId=='" + userId + "')].createDate").isNotEmpty());
        mvc.perform(post("/api/admin/members/" + userId + "/approve").header("Authorization", verifiedToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.aprvStatusCd").value("APPROVED"));
        assertEquals(List.of("MAIN"), menuIds(userToken));
        mvc.perform(get("/api/admin/members").header("Authorization", userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        mvc.perform(post("/api/admin/members/" + userId + "/reject").header("Authorization", verifiedToken))
                .andExpect(jsonPath("$.data.aprvStatusCd").value("REJECTED"));
    }

    @Test
    void adminIsDecidedByRoleMappingNotRoleCode() throws Exception {
        when(googleTokenVerifier.verify("admin"))
                .thenReturn(new GoogleUser("db-test-admin", "db-test-admin@example.com", "관리자"));
        when(googleTokenVerifier.verify("other"))
                .thenReturn(new GoogleUser("db-test-other", "d@example.com", "회원"));
        String admin = login("admin");
        String token = "Bearer " + JsonPath.<String>read(admin, "$.data.accessToken");

        // ROLE_CD 는 ADMIN 그대로 두고 매핑만 끈다.
        jdbc.update("UPDATE TCS_REL_MBR_ROLE SET USE_YN = 'N' WHERE MBR_ID = ? AND ROLE_ID = 'ROLE_ADMIN'",
                JsonPath.<String>read(admin, "$.data.member.mbrId"));
        // 테스트는 한 트랜잭션이라 MyBatis 캐시가 남는다. 다른 계정의 로그인(쓰기)으로 비운다.
        login("other");

        mvc.perform(get("/api/auth/me").header("Authorization", token))
                .andExpect(jsonPath("$.data.roleCd").value("USER"));
        mvc.perform(get("/api/admin/members").header("Authorization", token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        assertEquals(List.of("MAIN"), menuIds(token));
    }

    private List<String> menuIds(String token) throws Exception {
        String body = mvc.perform(get("/api/menus").header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        // 게시판 메뉴는 DB 에서 켜고 끄며 늘릴 수 있어, 로그인·권한 확인에서는 뺀다.
        List<String> ids = JsonPath.read(body, "$.data[*].menuId");
        return ids.stream().filter(id -> !id.startsWith("BOARD")).toList();
    }

    private String activeRoles(String mbrId) {
        return jdbc.queryForObject("SELECT LISTAGG(ROLE_ID, ',') WITHIN GROUP (ORDER BY ROLE_ID) "
                + "FROM TCS_REL_MBR_ROLE WHERE MBR_ID = ? AND USE_YN = 'Y'", String.class, mbrId);
    }

    /** OTP 를 등록(setup, confirm)한 뒤 다시 확인(verify)해 받은 Authorization 값을 돌려준다. */
    private String registerAndVerifyOtp(String token) throws Exception {
        String setup = mvc.perform(post("/api/admin/otp/setup").header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String secret = JsonPath.read(setup, "$.data.secret");
        long step = Instant.now().getEpochSecond() / 30;
        postCode("/api/admin/otp/confirm", token, TestOtpCodes.code(secret, step));
        mvc.perform(get("/api/admin/members").header("Authorization", token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("OTP_REQUIRED"));

        // 한 번 쓴 구간의 코드는 다시 받지 않으므로 다음 구간 코드를 쓴다.
        String verified = postCode("/api/admin/otp/verify", token, TestOtpCodes.code(secret, step + 1));
        return "Bearer " + JsonPath.<String>read(verified, "$.data.accessToken");
    }

    private String postCode(String path, String token, String code) throws Exception {
        return mvc.perform(post(path).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private String login(String idToken) throws Exception {
        return mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"" + idToken + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }
}
