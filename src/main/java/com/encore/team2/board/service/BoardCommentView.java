package com.encore.team2.board.service;

import java.time.OffsetDateTime;

/**
 * 화면에 보내는 댓글. 삭제한 댓글은 답글의 자리를 남기려고 내용과 작성자 없이 보낸다.
 *
 * @since 2027. 01. 02
 */
public record BoardCommentView(int commentNo, Integer parentCommentNo, String contentTxt, boolean deleted,
        String createUserNm, OffsetDateTime createDate, boolean canDelete) {

    static BoardCommentView of(BoardComment comment, boolean canDelete) {
        boolean deleted = comment.deleted();
        return new BoardCommentView(comment.commentNo(), comment.parentCommentNo(),
                deleted ? null : comment.contentTxt(), deleted, deleted ? null : comment.createUserNm(),
                comment.createDate(), !deleted && canDelete);
    }
}
