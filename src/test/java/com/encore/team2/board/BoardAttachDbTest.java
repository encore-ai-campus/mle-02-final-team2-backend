package com.encore.team2.board;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.encore.team2.auth.service.GoogleTokenVerifier;
import com.encore.team2.auth.service.GoogleUser;
import com.jayway.jsonpath.JsonPath;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * 실제 Oracle 과 실제 버킷에서 첨부 올리기·내려받기·제한·삭제를 확인한다. DB 는 롤백하고, 버킷의 객체는 남는다.
 * TEAM2_DB_TEST=true, SPRING_DATASOURCE_*, APP_STORAGE_PARURL 환경 변수가 있을 때만 실행한다.
 */
@EnabledIfEnvironmentVariable(named = "TEAM2_DB_TEST", matches = "true")
@EnabledIfEnvironmentVariable(named = "APP_STORAGE_PARURL", matches = "https://.+")
@SpringBootTest(properties = {"app.secret-file=none", "app.security.jwt.secret=" + BoardAttachDbTest.SECRET})
@ActiveProfiles("db")
@AutoConfigureMockMvc
@Transactional
class BoardAttachDbTest {

    static final String SECRET = "board-db-test-secret-0123456789-0123456789";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private GoogleTokenVerifier googleTokenVerifier;

    @Test
    void attachLifecycle() throws Exception {
        String owner = login("owner");
        String other = login("other");
        String boardId = BoardTestData.board(jdbc, true);
        String pages = "/api/boards/" + boardId + "/pages";
        String pageId = JsonPath.read(ok(post(pages).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("title", "첨부", "contentTxt", "{\"type\":\"doc\"}"))),
                owner), "$.data.boardPageId");
        String attaches = pages + "/" + pageId + "/attachments";
        byte[] png = new byte[100_000];
        System.arraycopy(new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A}, 0, png, 0, 8);
        png[png.length - 1] = 7;

        String uploaded = ok(upload(attaches, "표 그림.png", png), owner);
        String body = ok(get(attaches), other);
        assertTrue(!body.contains("storageKey") && !body.contains("objectstorage"), "저장 위치가 응답에 없어야 한다");
        int no = JsonPath.read(uploaded, "$.data.attachNo");
        byte[] downloaded = mvc.perform(get(attaches + "/" + no).header("Authorization", other))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.startsWith("attachment;")))
                .andExpect(header().string("Content-Type", "image/png"))
                .andReturn().getResponse().getContentAsByteArray();
        assertArrayEquals(png, downloaded);

        // 이름만 바꾼 파일, 받지 않는 확장자, 큰 파일은 거절한다.
        reject(upload(attaches, "a.pdf", png), owner, 400, "UNSUPPORTED_FILE");
        reject(upload(attaches, "a.svg", "<svg/>".getBytes(StandardCharsets.UTF_8)), owner, 400, "UNSUPPORTED_FILE");
        reject(upload(attaches, "big.png", new byte[10 * 1024 * 1024 + 1]), owner, 413, "FILE_TOO_LARGE");

        mvc.perform(delete(attaches + "/" + no).header("Authorization", other)).andExpect(status().isForbidden());

        // 삭제한 페이지의 첨부는 작성자만 받는다.
        ok(delete(pages + "/" + pageId + "?versionNo=1"), owner);
        mvc.perform(get(attaches + "/" + no).header("Authorization", other)).andExpect(status().isNotFound());
        ok(get(attaches + "/" + no), owner);
        ok(post(pages + "/" + pageId + "/restore"), owner);

        ok(delete(attaches + "/" + no), owner);
        mvc.perform(get(attaches + "/" + no).header("Authorization", owner)).andExpect(status().isNotFound());

        // 조회만 되는 게시판에는 올릴 수 없고, 저장소에 보내기 전에 막는다.
        String notice = "/api/boards/" + BoardTestData.board(jdbc, false) + "/pages";
        reject(upload(notice + "/" + pageId + "/attachments", "x.png", png), owner, 403, "FORBIDDEN");

        // 30개가 차면 더 올리지 못한다.
        for (int i = 0; i < 30; i++) {
            jdbc.update("INSERT INTO TCS_BOARD_PAGE_ATTACH (BOARD_ID, BOARD_PAGE_ID, ATTACH_NO, ORIGINAL_FILE_NM, "
                    + "STORAGE_KEY, FILE_SIZE, MIME_TYPE, CREATE_USER_ID, UPDATE_USER_ID) "
                    + "VALUES (?, ?, ?, 'x.png', 'x', 1, 'image/png', 'test', 'test')", boardId, pageId, 100 + i);
        }
        reject(upload(attaches, "one-more.png", png), owner, 409, "ATTACH_LIMIT");
    }

    private static MockHttpServletRequestBuilder upload(String url, String name, byte[] bytes) {
        return post(url).contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header("X-File-Name", URLEncoder.encode(name, StandardCharsets.UTF_8))
                .content(bytes);
    }

    private void reject(MockHttpServletRequestBuilder request, String token, int code, String error) throws Exception {
        mvc.perform(request.header("Authorization", token))
                .andExpect(status().is(code)).andExpect(jsonPath("$.error.code").value(error));
    }

    /** 가입시키고 바로 승인한 회원의 Authorization 값 */
    private String login(String name) throws Exception {
        when(googleTokenVerifier.verify(name))
                .thenReturn(new GoogleUser("db-test-" + name, name + "@example.com", name));
        String body = mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"" + name + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        jdbc.update("UPDATE TCS_MBR SET APRV_STATUS_CD = 'APPROVED' WHERE MBR_ID = ?",
                JsonPath.<String>read(body, "$.data.member.mbrId"));
        return "Bearer " + JsonPath.<String>read(body, "$.data.accessToken");
    }

    private String ok(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mvc.perform(request.header("Authorization", token)).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
