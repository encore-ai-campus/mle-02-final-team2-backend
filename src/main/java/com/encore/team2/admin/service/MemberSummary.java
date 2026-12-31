package com.encore.team2.admin.service;

import java.time.OffsetDateTime;

/**
 * 관리자 화면의 회원 목록 한 줄. MyBatis 가 생성자 순서로 채우므로 SELECT 컬럼 순서를 맞춘다.
 *
 * @since 2027. 01. 01
 */
public record MemberSummary(String mbrId, String eml, String mbrNm, OffsetDateTime createDate,
        OffsetDateTime lastLgnAt, String aprvStatusCd, String roleCd) {
}
