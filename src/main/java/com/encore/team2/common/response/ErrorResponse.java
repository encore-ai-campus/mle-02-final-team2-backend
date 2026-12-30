package com.encore.team2.common.response;

/**
 * 공통 오류 응답. 모든 실패 응답은 {"code": "...", "message": "..."} 형식이다.
 * 성공 응답은 감싸지 않고 데이터를 그대로 반환한다.
 *
 * @param code    화면에서 분기할 때 쓰는 고정 코드
 * @param message 사용자에게 보여 줄 설명 (내부 주소나 원인 상세를 담지 않는다)
 * @since 2026. 12. 30
 */
public record ErrorResponse(String code, String message) {
}
