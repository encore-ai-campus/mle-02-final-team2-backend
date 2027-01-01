package com.encore.team2.admin.mapper;

import com.encore.team2.admin.otp.OtpRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 관리자 OTP 와 복구 코드. 행은 지우지 않고 상태와 사용 일시만 바꾼다.
 *
 * @since 2027. 01. 01
 */
@Mapper
public interface OtpMapper {

    /** 같은 회원의 OTP 변경이 겹치지 않게 회원 행을 잠근다. */
    String selectMemberForUpdate(@Param("mbrId") String mbrId);

    /** 폐기하지 않은 가장 최근 OTP */
    OtpRecord selectCurrent(@Param("mbrId") String mbrId);

    /** 사용 중인 OTP 번호. 없으면 null */
    Integer selectActiveOtpNo(@Param("mbrId") String mbrId);

    int selectNextOtpNo(@Param("mbrId") String mbrId);

    void insertOtp(@Param("mbrId") String mbrId, @Param("otpNo") int otpNo, @Param("secret") String secret);

    void updateActive(@Param("mbrId") String mbrId, @Param("otpNo") int otpNo, @Param("step") long step);

    /** 성공 처리. step 이 null 이면 마지막 사용 구간을 그대로 둔다. */
    void updateSuccess(@Param("mbrId") String mbrId, @Param("otpNo") int otpNo, @Param("step") Long step);

    void updateFail(@Param("mbrId") String mbrId, @Param("otpNo") int otpNo, @Param("lock") boolean lock);

    void insertRecovery(@Param("mbrId") String mbrId, @Param("otpNo") int otpNo, @Param("rcvrNo") int rcvrNo,
            @Param("hash") String hash);

    /** 쓰지 않은 복구 코드를 사용 처리한다. 바꾼 행 수를 돌려준다. */
    int updateRecoveryUsed(@Param("mbrId") String mbrId, @Param("otpNo") int otpNo, @Param("hash") String hash);

    int selectRecoveryRemaining(@Param("mbrId") String mbrId, @Param("otpNo") int otpNo);
}
