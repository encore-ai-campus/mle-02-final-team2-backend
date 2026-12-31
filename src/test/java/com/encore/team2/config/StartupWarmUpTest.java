package com.encore.team2.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.encore.team2.auth.mapper.MemberMapper;
import com.encore.team2.auth.service.GoogleTokenVerifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** 미리 준비가 실패해도 예외가 밖으로 나가지 않고 다음 단계가 실행되는지 확인한다. */
@ExtendWith(OutputCaptureExtension.class)
class StartupWarmUpTest {

    @Test
    void dbFailureDoesNotStopTheRest(CapturedOutput output) throws Exception {
        MemberMapper mapper = mock(MemberMapper.class);
        GoogleTokenVerifier verifier = mock(GoogleTokenVerifier.class);
        when(mapper.selectById("-")).thenThrow(new IllegalStateException("db-address-secret"));

        new StartupWarmUp(mapper, verifier).warmUp();

        verify(verifier).loadPublicKeys();
        assertTrue(output.getAll().contains("미리 준비 실패: DB 연결 type=IllegalStateException"));
        assertFalse(output.getAll().contains("db-address-secret"));
    }
}
