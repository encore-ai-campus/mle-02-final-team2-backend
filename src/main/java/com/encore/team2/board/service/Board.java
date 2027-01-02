package com.encore.team2.board.service;

/**
 * 게시판 한 건과 요청한 회원이 할 수 있는 일. MyBatis 가 생성자 순서로 채우므로 SELECT 컬럼 순서를 맞춘다.
 *
 * @param canCreate 페이지·첨부를 만들 수 있는지
 * @param canUpdate 페이지를 고칠 수 있는지
 * @param canDelete 삭제·복구할 수 있는지. 남의 글까지 되는 것은 아니고 작성자·관리자 규칙이 따로 있다.
 * @since 2027. 01. 02
 */
public record Board(String boardId, String boardNm, String boardDesc, boolean canCreate, boolean canUpdate,
        boolean canDelete) {
}
