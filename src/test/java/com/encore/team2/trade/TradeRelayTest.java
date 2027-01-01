package com.encore.team2.trade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.encore.team2.auth.mapper.MemberMapper;
import com.encore.team2.auth.service.Member;
import com.encore.team2.common.exception.ApiException;
import com.encore.team2.config.FastApiProperties;
import com.encore.team2.trade.service.FastApiClient;
import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.ObjectMapper;

/** 승인 회원만 쓰고, 토큰이 밖으로 나가지 않고, AI 서버 실패가 알맞은 오류가 되는지 가짜 AI 서버로 확인한다. */
@SpringBootTest(properties = "app.secret-file=none")
@AutoConfigureMockMvc
class TradeRelayTest {

    private static final String TOKEN = "test-internal-token-0123456789abcdef";
    private static final String JOB = "0123456789abcdef0123456789abcdef";
    private static final List<String> seen = new ArrayList<>();
    private static final HttpServer server = start();

    private static volatile int replyStatus;
    private static volatile String replyBody;
    private static volatile long delayMillis;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private MemberMapper mapper;

    @DynamicPropertySource
    static void fastApi(DynamicPropertyRegistry registry) {
        registry.add("app.fastapi.base-url", () -> "http://127.0.0.1:" + server.getAddress().getPort());
        registry.add("app.fastapi.internal-token", () -> TOKEN);
        registry.add("app.fastapi.read-timeout", () -> "1s");
    }

    @AfterAll
    static void stop() {
        server.stop(0);
    }

    @BeforeEach
    void setUp() {
        member("m1", Member.APPROVED);
        member("m2", Member.APPROVED);
        member("waiting", Member.PENDING);
        seen.clear();
        delayMillis = 0;
        reply(202, "{\"status\":\"SUCCESS\",\"data\":{\"jobId\":\"" + JOB + "\",\"jobStatus\":\"QUEUED\"}}");
    }

    @Test
    void onlyApprovedMembersCanAsk() throws Exception {
        mvc.perform(post("/api/trade/jobs").contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"q\"}"))
                .andExpect(status().isUnauthorized());
        ask("waiting").andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("APPROVAL_PENDING"));
        assertEquals(List.of(), seen);
    }

    @Test
    void relaysQuestionWithServerSideTokenAndMemberId() throws Exception {
        String response = ask("m1").andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.jobId").value(JOB))
                .andReturn().getResponse().getContentAsString();

        assertFalse(response.contains(TOKEN));
        assertEquals("POST /internal/v1/trade/jobs token=" + TOKEN + " member=m1", seen.get(0));
    }

    @Test
    void jobIsVisibleOnlyToItsOwnerAndHidesInternalFields() throws Exception {
        ask("m1").andExpect(status().isAccepted());
        reply(200, "{\"status\":\"SUCCESS\",\"data\":{\"jobId\":\"" + JOB
                + "\",\"jobStatus\":\"DONE\",\"llm\":\"local\",\"result\":{\"answer\":\"답\"}}}");

        mvc.perform(get("/api/trade/jobs/" + JOB).with(as("m1"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.result.answer").value("답"))
                .andExpect(jsonPath("$.data.llm").doesNotExist());
        mvc.perform(get("/api/trade/jobs/" + JOB).with(as("m2"))).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("JOB_NOT_FOUND"));
        mvc.perform(post("/api/trade/jobs").with(as("m2")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"q\",\"previousJobId\":\"" + JOB + "\"}"))
                .andExpect(jsonPath("$.error.code").value("PREVIOUS_JOB_NOT_FOUND"));
    }

    @Test
    void emptyQuestionIsRejectedBeforeRelay() throws Exception {
        mvc.perform(post("/api/trade/jobs").with(as("m1")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        assertEquals(List.of(), seen);
    }

    @Test
    void onlyApprovedMembersCanSendPhotos() throws Exception {
        mvc.perform(post("/api/trade/photos").contentType(MediaType.IMAGE_JPEG).content(jpeg(10)))
                .andExpect(status().isUnauthorized());
        photo("waiting", jpeg(10)).andExpect(status().isForbidden());
        assertEquals(List.of(), seen);
    }

    @Test
    void relaysPhotoAsJpeg() throws Exception {
        reply(200, "{\"status\":\"SUCCESS\",\"data\":{\"photoKind\":\"OBJECT\",\"fields\":[]}}");

        photo("m1", jpeg(100)).andExpect(status().isOk()).andExpect(jsonPath("$.data.photoKind").value("OBJECT"));

        assertEquals("POST /internal/v1/trade/photos token=" + TOKEN + " member=m1", seen.get(0));
    }

    @Test
    void badPhotosAreRejectedBeforeRelay() throws Exception {
        photo("m1", "not a photo".getBytes(StandardCharsets.UTF_8)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_PHOTO"));
        photo("m1", jpeg(2_000_000)).andExpect(status().is(413))
                .andExpect(jsonPath("$.error.code").value("PHOTO_TOO_LARGE"));
        mvc.perform(post("/api/trade/photos").with(as("m1")).contentType(MediaType.IMAGE_PNG).content(jpeg(10)))
                .andExpect(status().isBadRequest());
        assertEquals(List.of(), seen);
    }

    @Test
    void photoCountPerMinuteIsLimitedPerMember() throws Exception {
        reply(200, "{\"status\":\"SUCCESS\",\"data\":{\"photoKind\":\"OBJECT\",\"fields\":[]}}");
        member("busy", Member.APPROVED);

        for (int i = 0; i < 10; i++) {
            photo("busy", jpeg(10)).andExpect(status().isOk());
        }

        photo("busy", jpeg(10)).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error.code").value("TOO_MANY_PHOTOS"));
        photo("m2", jpeg(10)).andExpect(status().isOk());
    }

    @Test
    void upstreamFailuresBecomeReadableErrors() throws Exception {
        expect(401, "{\"error\":{\"code\":\"UNAUTHORIZED\"}}", 503, "AI_SERVER_UNAVAILABLE");
        expect(429, "{\"error\":{\"code\":\"BUSY\"}}", 429, "BUSY");
        expect(530, "<html>tunnel error</html>", 503, "AI_SERVER_OFFLINE");
        expect(500, "{\"error\":{\"code\":\"INTERNAL_ERROR\"}}", 502, "AI_SERVER_ERROR");
    }

    @Test
    void slowServerTimesOut() throws Exception {
        delayMillis = 3000;

        ask("m1").andExpect(status().isGatewayTimeout()).andExpect(jsonPath("$.error.code").value("AI_SERVER_TIMEOUT"));
    }

    @Test
    void stoppedServerIsReportedAsOffline() throws IOException {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        FastApiClient client = new FastApiClient(new FastApiProperties(URI.create("http://127.0.0.1:" + port), TOKEN,
                Duration.ofSeconds(1), Duration.ofSeconds(1)), objectMapper);

        ApiException error = assertThrows(ApiException.class,
                () -> client.call(HttpMethod.GET, "/internal/v1/trade/sources", "m1", "r", null));

        assertEquals("AI_SERVER_OFFLINE", error.getCode());
        assertEquals("질문 서버가 잠시 꺼져 있습니다. 잠시 뒤 다시 시도해 주세요.", error.getMessage());
    }

    private void expect(int upstream, String body, int expected, String code) throws Exception {
        reply(upstream, body);
        String response = ask("m1").andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertEquals(code, JsonPath.read(response, "$.error.code"));
    }

    private org.springframework.test.web.servlet.ResultActions ask(String memberId) throws Exception {
        return mvc.perform(post("/api/trade/jobs").with(as(memberId)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"q\"}"));
    }

    private org.springframework.test.web.servlet.ResultActions photo(String memberId, byte[] body) throws Exception {
        return mvc.perform(post("/api/trade/photos").with(as(memberId)).contentType(MediaType.IMAGE_JPEG)
                .content(body));
    }

    /** JPEG 시작 표시만 갖춘 지정 길이의 본문 */
    private static byte[] jpeg(int length) {
        byte[] bytes = new byte[length];
        bytes[0] = (byte) 0xFF;
        bytes[1] = (byte) 0xD8;
        bytes[2] = (byte) 0xFF;
        return bytes;
    }

    private static RequestPostProcessor as(String memberId) {
        return jwt().jwt(token -> token.subject(memberId));
    }

    private void member(String id, String approval) {
        when(mapper.selectById(id)).thenReturn(new Member(id, "a@example.com", "이름", approval, Member.USER));
    }

    private static void reply(int status, String body) {
        replyStatus = status;
        replyBody = body;
    }

    private static HttpServer start() {
        try {
            HttpServer http = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            http.createContext("/", exchange -> {
                seen.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath()
                        + " token=" + exchange.getRequestHeaders().getFirst("X-Internal-Token")
                        + " member=" + exchange.getRequestHeaders().getFirst("X-Member-Id"));
                exchange.getRequestBody().readAllBytes();
                try {
                    Thread.sleep(delayMillis);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                byte[] bytes = replyBody.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(replyStatus, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            // 지연 시험의 대기가 다음 시험의 요청을 막지 않게 요청마다 따로 처리한다.
            http.setExecutor(Executors.newCachedThreadPool(task -> {
                Thread thread = new Thread(task);
                thread.setDaemon(true);
                return thread;
            }));
            http.start();
            return http;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
