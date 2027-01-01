package com.encore.team2.config;

import java.time.Duration;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 관리자 OTP 설정. 암호화 키는 저장소 밖 비밀 설정(app.security.otp.enc-key)에만 둔다.
 * 키가 없거나 32바이트가 아니면 관리자 기능을 열지 않는다.
 *
 * @since 2027. 01. 01
 */
@Component
public class OtpProperties {

    private static final int KEY_BYTES = 32;

    private final byte[] key;
    private final Duration verifiedTtl;

    public OtpProperties(@Value("${app.security.otp.enc-key:}") String encKey,
            @Value("${app.security.otp.verified-ttl:4h}") Duration verifiedTtl) {
        this.key = decode(encKey);
        this.verifiedTtl = verifiedTtl;
    }

    /** Base64 가 아니면 빈 배열. 기동은 계속하고 OTP 기능만 닫는다. */
    private static byte[] decode(String value) {
        try {
            return Base64.getDecoder().decode(value.trim());
        } catch (IllegalArgumentException e) {
            return new byte[0];
        }
    }

    /** 암호화 키가 32바이트인지 */
    public boolean isConfigured() {
        return key.length == KEY_BYTES;
    }

    /** 암호화 키의 복사본 */
    public byte[] key() {
        return key.clone();
    }

    /** OTP 를 확인한 토큰의 유효 시간 */
    public Duration verifiedTtl() {
        return verifiedTtl;
    }
}
