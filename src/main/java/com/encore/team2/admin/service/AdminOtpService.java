package com.encore.team2.admin.service;

import com.encore.team2.admin.mapper.OtpMapper;
import com.encore.team2.admin.otp.OtpCrypto;
import com.encore.team2.admin.otp.OtpRecord;
import com.encore.team2.admin.otp.Totp;
import com.encore.team2.common.exception.ApiException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * 관리자 OTP 등록과 확인.
 * 틀린 코드는 예외가 아니라 결과 값으로 돌려준다. 예외를 던지면 트랜잭션이 되돌아가 실패 횟수가 남지 않는다.
 *
 * @since 2027. 01. 01
 */
@Service
@Profile("db")
public class AdminOtpService {

    // 이 횟수째 실패에 잠근다.
    static final int MAX_FAILURES = 5;
    static final int RECOVERY_CODES = 10;

    /** 확인 결과 */
    public enum Outcome {
        OK, INVALID, LOCKED
    }

    /** 확인 결과와 새 토큰에 필요한 값. 실패면 otpNo 는 0 이고 복구 코드는 비어 있다. */
    public record Verification(Outcome outcome, int otpNo, List<String> recoveryCodes, int recoveryRemaining) {

        /** 실패 결과 */
        static Verification failed(Outcome outcome) {
            return new Verification(outcome, 0, List.of(), 0);
        }
    }

    private final OtpMapper mapper;
    private final OtpCrypto crypto;

    public AdminOtpService(OtpMapper mapper, OtpCrypto crypto) {
        this.mapper = mapper;
        this.crypto = crypto;
    }

    /** 등록용 비밀키. 확인하지 않은 키가 있으면 다시 쓰고, 이미 등록했으면 거절한다. */
    public byte[] insertSetup(String mbrId) {
        mapper.selectMemberForUpdate(mbrId);
        OtpRecord current = mapper.selectCurrent(mbrId);
        if (current != null) {
            if (OtpRecord.ACTIVE.equals(current.otpStatusCd())) {
                throw ApiException.conflict();
            }
            return crypto.decrypt(current.scrtEncTxt(), mbrId, current.otpNo());
        }
        byte[] secret = crypto.newSecret();
        int otpNo = mapper.selectNewOtpNo();
        mapper.insertOtp(mbrId, otpNo, crypto.encrypt(secret, mbrId, otpNo));
        return secret;
    }

    /** 첫 코드를 확인해 등록을 마치고 복구 코드를 만든다. */
    public Verification updateConfirm(String mbrId, String code) {
        OtpRecord otp = lockCurrent(mbrId, OtpRecord.PENDING);
        if (otp.locked() == 1) {
            return Verification.failed(Outcome.LOCKED);
        }
        OptionalLong step = match(otp, mbrId, code);
        if (step.isEmpty()) {
            return fail(mbrId, otp);
        }
        mapper.updateActive(mbrId, otp.otpNo(), step.getAsLong());
        List<String> codes = new ArrayList<>();
        for (int i = 0; i < RECOVERY_CODES; i++) {
            String recovery = crypto.newRecoveryCode();
            codes.add(recovery);
            mapper.insertRecovery(mbrId, otp.otpNo(), crypto.hashRecoveryCode(recovery));
        }
        return new Verification(Outcome.OK, otp.otpNo(), codes, codes.size());
    }

    /** OTP 6자리 또는 복구 코드 확인 */
    public Verification updateVerify(String mbrId, String code) {
        OtpRecord otp = lockCurrent(mbrId, OtpRecord.ACTIVE);
        if (otp.locked() == 1) {
            return Verification.failed(Outcome.LOCKED);
        }
        if (code.matches("\\d{6}")) {
            OptionalLong step = match(otp, mbrId, code);
            if (step.isEmpty()) {
                return fail(mbrId, otp);
            }
            mapper.updateSuccess(mbrId, otp.otpNo(), step.getAsLong());
        } else {
            if (mapper.updateRecoveryUsed(mbrId, otp.otpNo(), crypto.hashRecoveryCode(code)) != 1) {
                return fail(mbrId, otp);
            }
            mapper.updateSuccess(mbrId, otp.otpNo(), null);
        }
        return new Verification(Outcome.OK, otp.otpNo(), List.of(),
                mapper.selectRecoveryRemaining(mbrId, otp.otpNo()));
    }

    /** 회원 행을 잠그고 현재 OTP 를 읽는다. 상태가 다르면 409. */
    private OtpRecord lockCurrent(String mbrId, String status) {
        mapper.selectMemberForUpdate(mbrId);
        OtpRecord otp = mapper.selectCurrent(mbrId);
        if (otp == null || !status.equals(otp.otpStatusCd())) {
            throw ApiException.conflict();
        }
        return otp;
    }

    /** 비밀키를 풀어 코드를 비교한다. 맞으면 시간 구간 번호. */
    private OptionalLong match(OtpRecord otp, String mbrId, String code) {
        return Totp.match(crypto.decrypt(otp.scrtEncTxt(), mbrId, otp.otpNo()), code,
                Instant.now().getEpochSecond(), otp.lastStepNo());
    }

    /** 실패를 기록하고 결과를 돌려준다. */
    private Verification fail(String mbrId, OtpRecord otp) {
        boolean lock = otp.failCnt() + 1 >= MAX_FAILURES;
        mapper.updateFail(mbrId, otp.otpNo(), lock);
        return Verification.failed(lock ? Outcome.LOCKED : Outcome.INVALID);
    }
}
