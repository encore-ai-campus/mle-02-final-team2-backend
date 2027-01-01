package com.encore.team2.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.encore.team2.admin.mapper.OtpMapper;
import com.encore.team2.admin.otp.OtpCrypto;
import com.encore.team2.admin.otp.OtpRecord;
import com.encore.team2.admin.service.AdminOtpService;
import com.encore.team2.admin.service.AdminOtpService.Outcome;
import com.encore.team2.config.OtpProperties;
import java.time.Duration;
import java.util.Base64;
import org.junit.jupiter.api.Test;

/** 틀린 코드의 실패 횟수와 잠금, 복구 코드의 1회 사용을 DB 없이 확인한다. */
class AdminOtpServiceTest {

    private final OtpMapper mapper = mock(OtpMapper.class);
    private final OtpCrypto crypto = new OtpCrypto(
            new OtpProperties(Base64.getEncoder().encodeToString(new byte[32]), Duration.ofHours(4)));
    private final AdminOtpService service = new AdminOtpService(mapper, crypto);

    private void active(int failures, int locked) {
        when(mapper.selectCurrent("m1")).thenReturn(new OtpRecord(1, OtpRecord.ACTIVE,
                crypto.encrypt(crypto.newSecret(), "m1", 1), null, failures, locked));
    }

    @Test
    void wrongRecoveryCodeCountsAndFifthFailureLocks() {
        active(0, 0);
        assertEquals(Outcome.INVALID, service.updateVerify("m1", "AAAAA-AAAAA").outcome());
        verify(mapper).updateFail("m1", 1, false);

        active(4, 0);
        assertEquals(Outcome.LOCKED, service.updateVerify("m1", "AAAAA-AAAAA").outcome());
        verify(mapper).updateFail("m1", 1, true);
    }

    @Test
    void lockedOtpIsNotChecked() {
        active(0, 1);
        assertEquals(Outcome.LOCKED, service.updateVerify("m1", "AAAAA-AAAAA").outcome());
        verify(mapper, never()).updateRecoveryUsed(anyString(), anyInt(), anyString());
    }

    @Test
    void unusedRecoveryCodePasses() {
        active(0, 0);
        when(mapper.updateRecoveryUsed("m1", 1, crypto.hashRecoveryCode("AAAAA-AAAAA"))).thenReturn(1);
        when(mapper.selectRecoveryRemaining("m1", 1)).thenReturn(9);

        assertEquals(9, service.updateVerify("m1", "aaaaa aaaaa").recoveryRemaining());
    }

    @Test
    void firstSetupStoresEncryptedSecretOnly() {
        when(mapper.selectNextOtpNo("m1")).thenReturn(1);
        service.insertSetup("m1");
        verify(mapper, times(1)).insertOtp(any(), anyInt(), org.mockito.ArgumentMatchers.startsWith("v1:"));
    }
}
