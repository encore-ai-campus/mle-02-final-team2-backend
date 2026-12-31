package com.encore.team2.auth.service;

/**
 * 회원 조회 결과. MyBatis 가 생성자 순서로 채우므로 SELECT 컬럼 순서를 맞춘다.
 *
 * @param aprvStatusCd 승인 상태: PENDING, APPROVED, REJECTED
 * @param roleCd       권한: ADMIN, USER
 * @since 2026. 12. 31
 */
public record Member(String mbrId, String eml, String mbrNm, String aprvStatusCd, String roleCd) {

    public static final String PENDING = "PENDING";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";
    public static final String ADMIN = "ADMIN";
    public static final String USER = "USER";

    public boolean approved() {
        return APPROVED.equals(aprvStatusCd);
    }

    public boolean admin() {
        return approved() && ADMIN.equals(roleCd);
    }
}
