package com.encore.team2.board.service;

import java.time.OffsetDateTime;

/**
 * 페이지 조회 결과. SELECT 컬럼 순서를 맞춘다.
 *
 * @param contentTxt 본문 (Tiptap JSON 문자열)
 * @since 2027. 01. 02
 */
public record BoardPage(String boardPageId, String parentBoardPageId, String title, String contentTxt,
        String contentFormatCd, int versionNo, long viewCnt, String createUserId, String createUserNm,
        String updateUserNm, OffsetDateTime updateDate) {
}
