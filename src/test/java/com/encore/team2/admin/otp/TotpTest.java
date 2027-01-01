package com.encore.team2.admin.otp;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.encore.team2.config.OtpProperties;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import org.junit.jupiter.api.Test;

/** RFC 6238 예제 값, 재사용 차단, 암호문이 다른 행에서 풀리지 않는지 확인한다. */
class TotpTest {

    private static final byte[] SECRET = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    @Test
    void matchesRfcVectorsAndRejectsReuse() {
        // RFC 6238 부록 B 의 SHA1 값 94287082 의 뒤 6자리, 시각 59초(구간 1)
        assertEquals(1, Totp.match(SECRET, "287082", 59, null).orElseThrow());
        assertEquals("081804", Totp.code(SECRET, 1111111109L / 30));
        assertFalse(Totp.match(SECRET, "287082", 59, 1L).isPresent());
        assertFalse(Totp.match(SECRET, "287082", 59 + 120, null).isPresent());
    }

    @Test
    void base32MatchesAuthenticatorFormat() {
        assertEquals("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", Totp.base32(SECRET));
    }

    @Test
    void secretIsBoundToItsRow() {
        OtpCrypto crypto = new OtpCrypto(new OtpProperties(
                Base64.getEncoder().encodeToString(new byte[32]), Duration.ofHours(4)));
        String stored = crypto.encrypt(SECRET, "m1", 1);

        assertArrayEquals(SECRET, crypto.decrypt(stored, "m1", 1));
        assertThrows(IllegalStateException.class, () -> crypto.decrypt(stored, "m2", 1));
        assertThrows(IllegalStateException.class, () -> crypto.decrypt(stored, "m1", 2));
        assertEquals(crypto.hashRecoveryCode("abcde-fghij"), crypto.hashRecoveryCode("ABCDE FGHIJ"));
    }
}
