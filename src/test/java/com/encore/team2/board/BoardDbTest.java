package com.encore.team2.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.encore.team2.auth.service.GoogleTokenVerifier;
import com.encore.team2.auth.service.GoogleUser;
import com.jayway.jsonpath.JsonPath;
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
 * 실제 Oracle 에서 게시판의 만들기·저장 충돌·삭제 제한·복구·댓글을 확인한다. 끝나면 롤백한다 (시퀀스 번호는 소모된다).
 * TEAM2_DB_TEST=true 와 SPRING_DATASOURCE_* 환경 변수가 있을 때만 실행한다. 구글 검증만 대신한다.
 */
@EnabledIfEnvironmentVariable(named = "TEAM2_DB_TEST", matches = "true")
@SpringBootTest(properties = {"app.secret-file=none", "app.security.jwt.secret=" + BoardDbTest.SECRET,
        "app.admin.emails=boss@example.com"})
@ActiveProfiles("db")
@AutoConfigureMockMvc
@Transactional
class BoardDbTest {

    static final String SECRET = "board-db-test-secret-0123456789-0123456789";

    // 32,767바이트를 넘겨 CLOB 저장·조회를 확인하는 본문
    private static final String LONG_TEXT = "가".repeat(20_000);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private GoogleTokenVerifier googleTokenVerifier;

    @Test
    void pageLifecycle() throws Exception {
        String owner = login("owner");
        String other = login("other");
        String boardId = BoardTestData.board(jdbc, true);
        String pages = "/api/boards/" + boardId + "/pages";

        String created = ok(json(post(pages), Map.of("title", "상위", "contentTxt", doc(LONG_TEXT))), owner);
        String parentId = JsonPath.read(created, "$.data.boardPageId");
        assertEquals(doc(LONG_TEXT), JsonPath.read(created, "$.data.contentTxt"));
        String childId = JsonPath.read(ok(json(post(pages),
                Map.of("title", "하위", "contentTxt", doc("b"), "parentBoardPageId", parentId)), other),
                "$.data.boardPageId");
        String parent = pages + "/" + parentId;
        String child = pages + "/" + childId;

        // 다른 회원도 고칠 수 있고, 옛 버전으로 저장하면 충돌한다.
        ok(json(put(parent), Map.of("title", "상위 2", "contentTxt", doc("c"), "versionNo", 1)), other);
        mvc.perform(json(put(parent), Map.of("title", "x", "contentTxt", doc("d"), "versionNo", 1))
                        .header("Authorization", owner))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("VERSION_CONFLICT"));

        mvc.perform(delete(parent + "?versionNo=2").header("Authorization", other))
                .andExpect(status().isForbidden());
        mvc.perform(delete(parent + "?versionNo=2").header("Authorization", owner))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("HAS_CHILD"));
        ok(delete(child + "?versionNo=1"), other);
        ok(delete(parent + "?versionNo=2"), owner);
        mvc.perform(get(parent).header("Authorization", owner)).andExpect(status().isNotFound());
        mvc.perform(post(child + "/restore").header("Authorization", other))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("PARENT_DELETED"));
        assertEquals(parentId, JsonPath.read(ok(get(pages + "/deleted"), owner), "$.data[0].boardPageId"));
        ok(post(parent + "/restore"), owner);

        String versions = ok(get(parent + "/versions"), other);
        assertEquals(Integer.valueOf(4), JsonPath.read(versions, "$.data[0].versionNo"));
        assertEquals(doc(LONG_TEXT), JsonPath.read(ok(get(parent + "/versions/1"), other), "$.data.contentTxt"));
        ok(post(parent + "/views"), other);
        assertEquals(Integer.valueOf(1), JsonPath.read(ok(get(parent), other), "$.data.viewCnt"));

        ok(json(post(parent + "/comments"), Map.of("contentTxt", "댓글")), other);
        ok(json(post(parent + "/comments"), Map.of("contentTxt", "답글", "parentCommentNo", 1)), owner);
        mvc.perform(delete(parent + "/comments/2").header("Authorization", other))
                .andExpect(status().isForbidden());
        ok(delete(parent + "/comments/1"), other);
        String comments = ok(get(parent + "/comments"), owner);
        assertEquals(Boolean.TRUE, JsonPath.read(comments, "$.data[0].deleted"));
        assertEquals("답글", JsonPath.read(comments, "$.data[1].contentTxt"));
    }

    @Test
    void trashShowsOnlyRestorablePages() throws Exception {
        String owner = login("owner");
        String other = login("other");
        String admin = login("boss");
        String boardId = BoardTestData.board(jdbc, true);
        String pages = "/api/boards/" + boardId + "/pages";
        String pageId = JsonPath.read(ok(json(post(pages), Map.of("title", "휴지통", "contentTxt", doc("a"))), owner),
                "$.data.boardPageId");
        ok(delete(pages + "/" + pageId + "?versionNo=1"), owner);

        String mine = "$.data[?(@.boardPageId == '" + pageId + "')]";
        mvc.perform(get(pages + "/deleted").header("Authorization", owner))
                .andExpect(jsonPath(mine).isNotEmpty());
        mvc.perform(get(pages + "/deleted").header("Authorization", other))
                .andExpect(jsonPath(mine).isEmpty());
        mvc.perform(get(pages + "/deleted").header("Authorization", admin))
                .andExpect(jsonPath(mine).isNotEmpty());
        mvc.perform(post(pages + "/" + pageId + "/restore").header("Authorization", other))
                .andExpect(status().isForbidden());
        ok(post(pages + "/" + pageId + "/restore"), admin);
    }

    @Test
    void readOnlyBoardBlocksWritingByAddress() throws Exception {
        String user = login("owner");
        String admin = login("boss");
        String notice = BoardTestData.board(jdbc, false);
        String free = BoardTestData.board(jdbc, true);
        String pages = "/api/boards/" + notice + "/pages";
        Map<String, Object> body = Map.of("title", "공지", "contentTxt", doc("a"));

        String boards = ok(get("/api/boards"), user);
        assertEquals(Boolean.FALSE, JsonPath.<java.util.List<Boolean>>read(boards,
                "$.data[?(@.boardId == '" + notice + "')].canCreate").get(0));
        assertEquals(Boolean.TRUE, JsonPath.<java.util.List<Boolean>>read(boards,
                "$.data[?(@.boardId == '" + free + "')].canCreate").get(0));

        String pageId = JsonPath.read(ok(json(post(pages), body), admin), "$.data.boardPageId");
        String page = pages + "/" + pageId;

        // 일반 회원: 읽기와 댓글은 되고, 만들기·고치기·삭제·복구·첨부 삭제는 막힌다.
        assertEquals(Boolean.FALSE, JsonPath.read(ok(get(page), user), "$.data.canDelete"));
        ok(post(page + "/views"), user);
        ok(json(post(page + "/comments"), Map.of("contentTxt", "댓글")), user);
        ok(delete(page + "/comments/1"), user);
        forbidden(json(post(pages), body), user);
        forbidden(json(put(page), Map.of("title", "x", "contentTxt", doc("b"), "versionNo", 1)), user);
        forbidden(delete(page + "?versionNo=1"), user);
        forbidden(delete(page + "/attachments/1"), user);
        ok(delete(page + "?versionNo=1"), admin);
        forbidden(post(page + "/restore"), user);
        mvc.perform(get(pages + "/deleted").header("Authorization", user))
                .andExpect(jsonPath("$.data").isEmpty());
        ok(post(page + "/restore"), admin);

        // 다른 게시판 주소에 이 페이지 ID 를 넣어도 고칠 수 없다.
        mvc.perform(json(put("/api/boards/" + free + "/pages/" + pageId),
                        Map.of("title", "x", "contentTxt", doc("b"), "versionNo", 3)).header("Authorization", user))
                .andExpect(status().isNotFound());

        // 조회 권한이 없으면 게시판이 없는 것처럼 답한다.
        jdbc.update("UPDATE TCS_REL_ROLE_MENU SET READ_YN = 'N' WHERE MENU_ID = 'TEST_BOARD_RO' AND ROLE_ID = 'ROLE_USER'");
        mvc.perform(get(page).header("Authorization", user)).andExpect(status().isNotFound());
    }

    private void forbidden(MockHttpServletRequestBuilder request, String token) throws Exception {
        mvc.perform(request.header("Authorization", token)).andExpect(status().isForbidden());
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
                .getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, Map<String, Object> body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
    }

    private static String doc(String text) {
        return "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\""
                + text + "\"}]}]}";
    }
}
