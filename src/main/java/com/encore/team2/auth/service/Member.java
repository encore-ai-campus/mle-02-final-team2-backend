package com.encore.team2.auth.service;

/**
 * 회원 조회 결과. MyBatis 가 생성자 순서로 채우므로 SELECT 컬럼 순서를 맞춘다.
 *
 * @since 2026. 12. 31
 */
public record Member(String mbrId, String eml, String mbrNm) {
}
