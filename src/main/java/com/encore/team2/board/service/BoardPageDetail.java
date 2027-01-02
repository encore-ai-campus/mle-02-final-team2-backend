package com.encore.team2.board.service;

import java.time.OffsetDateTime;

/**
 * 화면에 보내는 페이지 한 건. 작성자의 회원 ID 는 보내지 않는다.
 *
 * @param canDelete 요청한 회원이 삭제할 수 있는지 (작성자 또는 관리자)
 * @since 2027. 01. 02
 */
public record BoardPageDetail(String boardPageId, String parentBoardPageId, String title, String contentTxt,
        String contentFormatCd, int versionNo, long viewCnt, String createUserNm, String updateUserNm,
        OffsetDateTime updateDate, boolean canDelete) {

    static BoardPageDetail of(BoardPage page, boolean canDelete) {
        return new BoardPageDetail(page.boardPageId(), page.parentBoardPageId(), page.title(), page.contentTxt(),
                page.contentFormatCd(), page.versionNo(), page.viewCnt(), page.createUserNm(), page.updateUserNm(),
                page.updateDate(), canDelete);
    }
}
