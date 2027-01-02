package com.encore.team2.board.service;

import java.time.OffsetDateTime;

/**
 * 첨부 조회 결과. SELECT 컬럼 순서를 맞춘다. storageKey 는 화면에 보내지 않는다.
 *
 * @since 2027. 01. 02
 */
public record BoardAttach(int attachNo, String originalFileNm, String storageKey, long fileSize, String mimeType,
        String createUserId, String createUserNm, OffsetDateTime createDate) {
}
