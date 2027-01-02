package com.encore.team2.board.service;

/**
 * 영구 삭제 결과.
 *
 * @param pageCount 지운 페이지 수(하위 포함)
 * @param attachCount 저장소에 파일이 남아 정리해야 하는 첨부 수
 * @since 2027. 01. 02
 */
public record BoardPurgeResult(int pageCount, int attachCount) {
}
