package com.encore.team2.admin.otp;

/**
 * 회원의 OTP 한 건. MyBatis 가 생성자 순서로 채우므로 SELECT 컬럼 순서를 맞춘다.
 *
 * @param locked 1 이면 실패가 많아 잠긴 상태
 * @since 2027. 01. 01
 */
public record OtpRecord(int otpNo, String otpStatusCd, String scrtEncTxt, Long lastStepNo, int failCnt, int locked) {

    public static final String PENDING = "PENDING";
    public static final String ACTIVE = "ACTIVE";
}
