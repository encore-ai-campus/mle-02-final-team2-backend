package com.encore.team2.board.service;

/**
 * 트리에서의 위치. 삭제한 페이지도 담는다. SELECT 컬럼 순서를 맞춘다.
 *
 * @since 2027. 01. 02
 */
public record BoardPagePosition(String boardPageId, String parentBoardPageId, int sortNo, String delYn) {

    boolean deleted() {
        return "Y".equals(delYn);
    }
}
