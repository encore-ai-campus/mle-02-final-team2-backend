package com.encore.team2.board.service;

/**
 * 쓰기 전에 잠근 페이지 행의 상태. SELECT 컬럼 순서를 맞춘다.
 *
 * @since 2027. 01. 02
 */
public record BoardPageLock(String parentBoardPageId, int versionNo, String delYn, String createUserId) {

    boolean deleted() {
        return "Y".equals(delYn);
    }
}
