package com.encore.team2.auth.service;

/**
 * 회원 조회 결과. MyBatis 가 생성자 순서로 채우므로 SELECT 컬럼 순서를 맞춘다.
 *
 * @param aprvStatusCd 승인 상태: PENDING, APPROVED, REJECTED
 * @param roleCd       권한: ADMIN, USER. TCS_REL_MBR_ROLE 에서 계산한 값이다.
 * @since 2026. 12. 31
 */
public record Member(String mbrId, String eml, String mbrNm, String aprvStatusCd, String roleCd) {

    public static final String PENDING = "PENDING";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";
    public static final String ADMIN = "ADMIN";
    public static final String USER = "USER";

    /** 승인된 회원인지 */
    public boolean approved() {
        return APPROVED.equals(aprvStatusCd);
    }

    /** 승인된 관리자인지. 거절·대기 상태면 권한이 ADMIN 이어도 아니다. */
    public boolean admin() {
        return approved() && ADMIN.equals(roleCd);
    }
}
