package com.encore.team2.admin.otp;

import java.io.ByteArrayOutputStream;

/** 다른 패키지의 테스트가 인증 앱 대신 6자리 코드를 만들 때 쓴다. */
public final class TestOtpCodes {

    private TestOtpCodes() {
    }

    /** 채움 문자 없는 Base32 비밀키와 30초 구간 번호로 코드를 만든다. */
    public static String code(String base32Secret, long step) {
        ByteArrayOutputStream secret = new ByteArrayOutputStream();
        int buffer = 0;
        int bits = 0;
        for (char c : base32Secret.toCharArray()) {
            buffer = (buffer << 5) | "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".indexOf(c);
            bits += 5;
            if (bits >= 8) {
                secret.write(buffer >> (bits - 8));
                bits -= 8;
            }
        }
        return Totp.code(secret.toByteArray(), step);
    }
}
