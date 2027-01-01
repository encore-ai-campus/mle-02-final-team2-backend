package com.encore.team2.common.exception;

import org.springframework.http.HttpStatus;

/**
 * 업무 처리 중 의도적으로 실패를 알릴 때 던지는 예외.
 * 메시지는 화면에 그대로 전달하므로 내부 주소나 원인 상세를 담지 않는다.
 *
 * @since 2026. 12. 30
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    /** status: HTTP 상태, code: 화면에서 분기할 고정 코드, message: 사용자에게 보여 줄 설명 */
    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    /** 요청 값 오류 (400) */
    public static ApiException invalid() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "요청 값이 올바르지 않습니다.");
    }

    /** 대상 없음 (404) */
    public static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "대상을 찾을 수 없습니다.");
    }

    /** 현재 상태와 충돌 (409) */
    public static ApiException conflict() {
        return new ApiException(HttpStatus.CONFLICT, "CONFLICT", "현재 상태에서 요청을 처리할 수 없습니다.");
    }

    /** 권한 없음 (403) */
    public static ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "접근 권한이 없습니다.");
    }
}
