package com.encore.team2.admin.otp;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.OptionalLong;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * RFC 6238 TOTP (HMAC-SHA1, 6자리, 30초). 인증 앱이 기본으로 쓰는 값이다.
 *
 * @since 2027. 01. 01
 */
public final class Totp {

    private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    // 코드 하나가 유효한 시간(초)
    private static final int STEP_SECONDS = 30;
    // 휴대폰 시계 차이를 앞뒤 한 구간까지 허용한다.
    private static final int WINDOW = 1;

    private Totp() {
    }

    /** 코드가 맞으면 그 코드의 시간 구간 번호. 이미 쓴 구간 이하는 받지 않는다. */
    public static OptionalLong match(byte[] secret, String code, long epochSeconds, Long lastStep) {
        long now = epochSeconds / STEP_SECONDS;
        for (long step = now - WINDOW; step <= now + WINDOW; step++) {
            if ((lastStep == null || step > lastStep) && MessageDigest.isEqual(
                    code(secret, step).getBytes(StandardCharsets.US_ASCII), code.getBytes(StandardCharsets.US_ASCII))) {
                return OptionalLong.of(step);
            }
        }
        return OptionalLong.empty();
    }

    /** 한 시간 구간의 6자리 코드 (RFC 4226 의 잘라 내기 방식) */
    static String code(byte[] secret, long step) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(secret, "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(step).array());
            int offset = hash[hash.length - 1] & 0x0f;
            int value = ByteBuffer.wrap(hash, offset, Integer.BYTES).getInt() & 0x7fffffff;
            return String.format("%06d", value % 1_000_000);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("TOTP 계산 실패", e);
        }
    }

    /** 인증 앱에 넣는 Base32 표기 (채움 문자 없음) */
    public static String base32(byte[] bytes) {
        StringBuilder out = new StringBuilder();
        int buffer = 0;
        int bits = 0;
        for (byte b : bytes) {
            buffer = (buffer << 8) | (b & 0xff);
            bits += 8;
            while (bits >= 5) {
                out.append(BASE32.charAt((buffer >> (bits - 5)) & 31));
                bits -= 5;
            }
        }
        if (bits > 0) {
            out.append(BASE32.charAt((buffer << (5 - bits)) & 31));
        }
        return out.toString();
    }
}
