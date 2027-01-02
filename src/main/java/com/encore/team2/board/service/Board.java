package com.encore.team2.board.service;

/**
 * 게시판 한 건. MyBatis 가 생성자 순서로 채우므로 SELECT 컬럼 순서를 맞춘다.
 *
 * @since 2027. 01. 02
 */
public record Board(String boardId, String boardNm, String boardDesc) {
}
