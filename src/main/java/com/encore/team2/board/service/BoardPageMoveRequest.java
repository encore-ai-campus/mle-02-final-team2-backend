package com.encore.team2.board.service;

/**
 * 페이지를 옮길 곳.
 *
 * @param parentBoardPageId 새 상위 페이지. 최상위면 null
 * @param beforeBoardPageId 이 페이지 앞에 둔다. 맨 뒤면 null
 * @since 2027. 01. 02
 */
public record BoardPageMoveRequest(String parentBoardPageId, String beforeBoardPageId) {
}
