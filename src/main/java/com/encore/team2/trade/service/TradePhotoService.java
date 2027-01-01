package com.encore.team2.trade.service;

import com.encore.team2.common.exception.ApiException;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/**
 * 사진 한 장을 AI 서버로 넘겨 읽은 결과를 돌려준다. 사진은 저장하지 않고 로그에 남기지 않는다.
 * 힙이 작아 한 장의 크기, 동시에 메모리에 두는 장수, 회원별 분당 장수를 제한한다.
 *
 * @since 2027. 01. 01
 */
@Service
public class TradePhotoService {

    static final int MAX_BYTES = 1_572_864; // 1.5MB
    static final int PER_MINUTE = 10; // 회원 한 명이 1분에 보낼 수 있는 장수
    private static final int CONCURRENT = 2; // 동시에 메모리에 두는 사진 수
    private static final long WAIT_SECONDS = 10; // 앞 사진을 기다리는 시간

    private final Semaphore slots = new Semaphore(CONCURRENT, true);
    // 서버 한 대의 메모리에만 둔다. 재시작하면 처음부터 다시 센다.
    private final Map<String, Deque<Instant>> recent = new ConcurrentHashMap<>();
    private final FastApiClient client;
    private final Clock clock;

    @Autowired
    public TradePhotoService(FastApiClient client) {
        this(client, Clock.systemUTC());
    }

    TradePhotoService(FastApiClient client, Clock clock) {
        this.client = client;
        this.clock = clock;
    }

    /**
     * 본문을 상한까지만 읽어 AI 서버에 넘기고 읽은 결과를 돌려준다.
     * 너무 크면 413, JPEG 가 아니면 400, 분당 상한이나 대기 초과면 429.
     */
    public JsonNode analyze(InputStream body, String memberId, String requestId) throws IOException {
        countOrReject(memberId);
        if (!acquire()) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "BUSY",
                    "처리 중인 사진이 많습니다. 잠시 뒤 다시 시도해 주세요.");
        }
        try {
            // 상한보다 1바이트 더 읽어 넘쳤는지 본다.
            byte[] photo = body.readNBytes(MAX_BYTES + 1);
            if (photo.length > MAX_BYTES) {
                throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "PHOTO_TOO_LARGE", "사진이 너무 큽니다.");
            }
            if (!isJpeg(photo)) {
                throw invalidPhoto();
            }
            return client.sendPhoto(memberId, requestId, photo);
        } finally {
            slots.release();
        }
    }

    /** 사진이 아니거나 JPEG 가 아닌 요청 (400) */
    public static ApiException invalidPhoto() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PHOTO", "읽을 수 없는 사진입니다.");
    }

    /** 최근 1분 장수에 이번 것을 더한다. 상한이면 429 */
    private void countOrReject(String memberId) {
        Instant now = clock.instant();
        Instant from = now.minus(Duration.ofMinutes(1));
        boolean[] accepted = {false};
        recent.compute(memberId, (id, times) -> {
            Deque<Instant> kept = times == null ? new ArrayDeque<>() : times;
            kept.removeIf(time -> !time.isAfter(from));
            if (kept.size() < PER_MINUTE) {
                kept.add(now);
                accepted[0] = true;
            }
            return kept;
        });
        if (!accepted[0]) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_PHOTOS",
                    "사진을 너무 자주 보냈습니다. 1분 뒤 다시 시도해 주세요.");
        }
    }

    private boolean acquire() {
        try {
            return slots.tryAcquire(WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static boolean isJpeg(byte[] bytes) {
        return bytes.length > 3 && bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xD8 && bytes[2] == (byte) 0xFF;
    }
}
