package com.encore.team2.board.service;

/**
 * 댓글 등록 요청.
 *
 * @param parentCommentNo 답글이면 원 댓글 번호, 아니면 null
 * @since 2027. 01. 02
 */
public record BoardCommentRequest(String contentTxt, Integer parentCommentNo) {
}
