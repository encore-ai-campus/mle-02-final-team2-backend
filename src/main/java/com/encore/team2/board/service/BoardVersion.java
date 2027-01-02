package com.encore.team2.board.service;

/**
 * 한 버전의 제목과 본문. SELECT 컬럼 순서를 맞춘다.
 *
 * @since 2027. 01. 02
 */
public record BoardVersion(int versionNo, String title, String contentTxt, String contentFormatCd) {
}
