package com.encore.team2.board.service;

import java.time.OffsetDateTime;

/**
 * 버전 이력 목록의 한 줄. SELECT 컬럼 순서를 맞춘다.
 *
 * @since 2027. 01. 02
 */
public record BoardVersionSummary(int versionNo, String title, String createUserNm, OffsetDateTime createDate) {
}
