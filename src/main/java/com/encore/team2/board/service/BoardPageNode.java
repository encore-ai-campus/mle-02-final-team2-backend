package com.encore.team2.board.service;

/**
 * 페이지 트리의 한 칸. 본문은 담지 않는다. SELECT 컬럼 순서를 맞춘다.
 *
 * @param parentBoardPageId 상위 페이지 ID. 최상위면 null
 * @since 2027. 01. 02
 */
public record BoardPageNode(String boardPageId, String parentBoardPageId, String title, int sortNo) {
}
