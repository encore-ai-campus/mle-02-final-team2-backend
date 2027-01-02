package com.encore.team2.auth.mapper;

import com.encore.team2.admin.service.MemberSummary;
import com.encore.team2.auth.service.Member;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 회원(TCS_MBR) Mapper. SQL 은 resources/mappers/auth/MemberMapper.xml 에 있다.
 *
 * @since 2026. 12. 31
 */
@Mapper
public interface MemberMapper {

    /** 로그인한 회원의 이메일, 이름, 최종 로그인 일시를 갱신한다. 회원이 없으면 0 을 반환한다. */
    int updateLogin(@Param("sub") String sub, @Param("email") String email, @Param("name") String name);

    /** 새 회원 ID (YYYYMMDD_NNNNNN) */
    String selectNewMbrId();

    /** 승인 대기 상태의 회원을 추가한다. */
    int insertMember(@Param("mbrId") String mbrId, @Param("sub") String sub,
            @Param("email") String email, @Param("name") String name);

    /** 구글 sub 로 회원 조회. 없으면 null */
    Member selectBySub(@Param("sub") String sub);

    /** 회원 ID 로 조회. 없으면 null */
    Member selectById(@Param("mbrId") String mbrId);

    /** 설정의 관리자 계정을 관리자·승인으로 맞춘다. 이미 그 상태면 0 을 반환한다. */
    int updateAdmin(@Param("mbrId") String mbrId);

    /** 설정에서 빠진 계정의 관리자 권한을 없앤다. */
    int updateNotAdmin(@Param("mbrId") String mbrId);

    /** 회원의 ROLE_CD 를 권한 매핑(TCS_REL_MBR_ROLE)에도 맞춘다. 조회와 권한 판정은 이 매핑을 기준으로 한다. */
    int mergeRoles(@Param("mbrId") String mbrId);

    /** 회원 목록. status 가 null 이면 전체 */
    List<MemberSummary> selectList(@Param("status") String status);

    /** 승인 상태를 바꾸고 바꾼 관리자를 남긴다. */
    int updateApproval(@Param("mbrId") String mbrId, @Param("status") String status,
            @Param("adminMbrId") String adminMbrId);
}
