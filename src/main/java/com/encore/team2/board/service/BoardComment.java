package com.encore.team2.board.service;

import java.time.OffsetDateTime;

/**
 * 댓글 조회 결과. SELECT 컬럼 순서를 맞춘다.
 *
 * @param parentCommentNo 답글이면 원 댓글 번호, 아니면 null
 * @since 2027. 01. 02
 */
public record BoardComment(int commentNo, Integer parentCommentNo, String contentTxt, String delYn,
        String createUserId, String createUserNm, OffsetDateTime createDate) {

    boolean deleted() {
        return "Y".equals(delYn);
    }
}
