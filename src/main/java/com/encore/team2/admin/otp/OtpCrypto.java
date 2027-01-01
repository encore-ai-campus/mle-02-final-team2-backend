package com.encore.team2.admin.otp;

import com.encore.team2.config.OtpProperties;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * OTP 비밀키 암호화(AES-256-GCM)와 복구 코드 생성·해시.
 * 암호문은 회원 ID 와 OTP 번호에 묶어 다른 행으로 옮기면 풀리지 않는다.
 *
 * @since 2027. 01. 01
 */
@Component
public class OtpCrypto {

    private static final String PREFIX = "v1:";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int SECRET_BYTES = 20;
    private static final int RECOVERY_LENGTH = 10;

    private final OtpProperties properties;
    private final SecureRandom random = new SecureRandom();

    public OtpCrypto(OtpProperties properties) {
        this.properties = properties;
    }

    /** 새 TOTP 비밀키 (20바이트 난수) */
    public byte[] newSecret() {
        byte[] secret = new byte[SECRET_BYTES];
        random.nextBytes(secret);
        return secret;
    }

    /** 비밀키를 암호화해 "v1:" + Base64(IV + 암호문) 문자열로 돌려준다. */
    public String encrypt(byte[] secret, String mbrId, int otpNo) {
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        byte[] sealed = cipher(Cipher.ENCRYPT_MODE, iv, mbrId, otpNo, secret);
        byte[] joined = Arrays.copyOf(iv, iv.length + sealed.length);
        System.arraycopy(sealed, 0, joined, iv.length, sealed.length);
        return PREFIX + Base64.getEncoder().encodeToString(joined);
    }

    /** encrypt 의 반대. 회원 ID 나 OTP 번호가 다르면 IllegalStateException. */
    public byte[] decrypt(String stored, String mbrId, int otpNo) {
        byte[] joined = Base64.getDecoder().decode(stored.substring(PREFIX.length()));
        return cipher(Cipher.DECRYPT_MODE, Arrays.copyOf(joined, IV_BYTES), mbrId, otpNo,
                Arrays.copyOfRange(joined, IV_BYTES, joined.length));
    }

    /** AES-GCM 한 번 처리. 회원 ID 와 OTP 번호를 추가 인증 값으로 넣는다. */
    private byte[] cipher(int mode, byte[] iv, String mbrId, int otpNo, byte[] input) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, new SecretKeySpec(properties.key(), "AES"), new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD((mbrId + "|" + otpNo).getBytes(StandardCharsets.UTF_8));
            return cipher.doFinal(input);
        } catch (GeneralSecurityException e) {
            // 예외 문구에 값이 섞이지 않게 종류만 남긴다.
            throw new IllegalStateException("OTP 비밀키 처리 실패: " + e.getClass().getSimpleName());
        }
    }

    /** 사용자에게 한 번만 보여 주는 복구 코드 (XXXXX-XXXXX) */
    public String newRecoveryCode() {
        byte[] bytes = new byte[RECOVERY_LENGTH];
        random.nextBytes(bytes);
        String code = Totp.base32(bytes).substring(0, RECOVERY_LENGTH);
        return code.substring(0, 5) + "-" + code.substring(5);
    }

    /** 입력의 대소문자, 공백, 하이픈 차이는 무시한다. */
    public String hashRecoveryCode(String code) {
        String normalized = code.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        // 암호화 키를 그대로 해시 키로 쓰지 않고 용도별로 파생한다.
        byte[] key = hmac(properties.key(), "recovery");
        return HexFormat.of().formatHex(hmac(key, normalized));
    }

    /** HMAC-SHA256 */
    private static byte[] hmac(byte[] key, String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("해시 계산 실패", e);
        }
    }
}
