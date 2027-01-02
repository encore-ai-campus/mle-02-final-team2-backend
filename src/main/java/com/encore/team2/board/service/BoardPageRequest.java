package com.encore.team2.board.service;

/**
 * 페이지 저장 요청.
 *
 * @param parentBoardPageId 새 페이지의 상위 페이지. 최상위면 null. 수정에서는 쓰지 않는다.
 * @param versionNo         수정할 때 읽었던 버전. 새 페이지에서는 쓰지 않는다.
 * @since 2027. 01. 02
 */
public record BoardPageRequest(String parentBoardPageId, String title, String contentTxt, Integer versionNo) {
}
