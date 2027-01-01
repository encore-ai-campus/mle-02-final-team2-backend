package com.encore.team2.common.response;

import org.slf4j.MDC;

/**
 * 공통 응답. 성공은 data, 실패는 error 에 내용을 담는다. /api/health 만 감싸지 않는다.
 *
 * @param requestId 요청 ID. 응답 헤더 X-Request-Id, 서버 로그와 같은 값
 * @param status    SUCCESS 또는 ERROR
 * @since 2027. 01. 01
 */
public record ApiResponse<T>(String requestId, String status, T data, ErrorDetail error) {

    public static final String SUCCESS = "SUCCESS";
    public static final String ERROR = "ERROR";

    /** MDC 와 로그에서 쓰는 요청 ID 이름 */
    public static final String REQUEST_ID_KEY = "requestId";

    /**
     * @param code    화면에서 분기할 때 쓰는 고정 코드
     * @param message 사용자에게 보여 줄 설명 (내부 주소나 원인 상세를 담지 않는다)
     */
    public record ErrorDetail(String code, String message) {
    }

    /** 성공 응답 */
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(MDC.get(REQUEST_ID_KEY), SUCCESS, data, null);
    }

    /** 실패 응답 */
    public static ApiResponse<Void> error(String code, String message) {
        return new ApiResponse<>(MDC.get(REQUEST_ID_KEY), ERROR, null, new ErrorDetail(code, message));
    }
}
