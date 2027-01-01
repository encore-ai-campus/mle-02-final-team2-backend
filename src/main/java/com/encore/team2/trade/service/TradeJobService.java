package com.encore.team2.trade.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/**
 * 품목분류 질문 중계. AI 서버는 작업 ID 만 알면 결과를 주므로, 누가 만든 작업인지 여기에서 확인한다.
 * 소유자는 메모리에 둔다. 서버를 다시 시작하면 사라져 다시 질문해야 한다.
 * 메서드 이름에 get, find 같은 접두어를 쓰면 DB 트랜잭션이 걸리므로 쓰지 않는다.
 *
 * @since 2027. 01. 01
 */
@Service
public class TradeJobService {

    // AI 서버가 끝난 작업을 1시간 보관하므로 처리 시간을 더해 넉넉히 둔다.
    private static final Duration KEEP = Duration.ofHours(2);
    private static final String JOBS = "/internal/v1/trade/jobs";

    /** 작업을 만든 회원과 소유 기록을 지울 시각 */
    private record Owner(String memberId, Instant expiresAt) {
    }

    private final Map<String, Owner> owners = new ConcurrentHashMap<>();
    private final FastApiClient client;

    public TradeJobService(FastApiClient client) {
        this.client = client;
    }

    /** 질문을 접수한다. 앞 작업을 잇는 경우 본인의 작업이어야 한다. */
    public TradeJobAccepted submit(TradeJobRequest request, String memberId, String requestId) {
        if (request.previousJobId() != null && !owns(memberId, request.previousJobId())) {
            throw FastApiClient.previousJobNotFound();
        }
        JsonNode data = client.call(HttpMethod.POST, JOBS, memberId, requestId, request);
        String jobId = data.path("jobId").asString("");
        owners.values().removeIf(owner -> owner.expiresAt().isBefore(Instant.now()));
        owners.put(jobId, new Owner(memberId, Instant.now().plus(KEEP)));
        return new TradeJobAccepted(jobId, data.path("jobStatus").asString(""));
    }

    /** 본인 작업의 상태와 결과. 남의 작업은 없는 작업과 똑같이 답한다. */
    public TradeJobView status(String jobId, String memberId, String requestId) {
        if (!owns(memberId, jobId)) {
            throw FastApiClient.jobNotFound();
        }
        JsonNode data = client.call(HttpMethod.GET, JOBS + "/{jobId}", memberId, requestId, null, jobId);
        return new TradeJobView(jobId, data.path("jobStatus").asString(""), data.get("progress"), data.get("result"),
                data.get("failure"));
    }

    /** 답변 근거 자료의 출처와 이용 조건 */
    public JsonNode sources(String memberId, String requestId) {
        return client.call(HttpMethod.GET, "/internal/v1/trade/sources", memberId, requestId, null);
    }

    /** 그 회원이 만든 작업이고 기록이 남아 있는지 */
    private boolean owns(String memberId, String jobId) {
        Owner owner = owners.get(jobId);
        return owner != null && owner.memberId().equals(memberId) && owner.expiresAt().isAfter(Instant.now());
    }
}
