package com.encore.team2.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** 공개 경로만 열리고 나머지는 차단되는지 확인한다. 외부 비밀 설정 없이 실행된다. */
@SpringBootTest(properties = "app.secret-file=none")
@AutoConfigureMockMvc
class SecurityPolicyTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.requestId").doesNotExist());
    }

    @Test
    void unregisteredPathRequiresLogin() throws Exception {
        mvc.perform(get("/api/unknown")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"))
                .andExpect(result -> assertEquals(result.getResponse().getHeader("X-Request-Id"),
                        JsonPath.read(result.getResponse().getContentAsString(), "$.requestId")));
    }

    @Test
    void tokenIsRejectedWhenJwtIsNotConfigured() throws Exception {
        mvc.perform(get("/api/unknown").header("Authorization", "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
    }
}
