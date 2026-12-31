package com.encore.team2.auth.mapper;

import com.encore.team2.admin.service.MemberSummary;
import com.encore.team2.auth.service.Member;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 회원(TEAM2_MBR) Mapper. SQL 은 resources/mappers/auth/MemberMapper.xml 에 있다. */
@Mapper
public interface MemberMapper {

    /** 로그인한 회원의 이메일, 이름, 최종 로그인 일시를 갱신한다. 회원이 없으면 0 을 반환한다. */
    int updateLogin(@Param("sub") String sub, @Param("email") String email, @Param("name") String name);

    String selectNewMbrId();

    int insertMember(@Param("mbrId") String mbrId, @Param("sub") String sub,
            @Param("email") String email, @Param("name") String name);

    Member selectBySub(@Param("sub") String sub);

    Member selectById(@Param("mbrId") String mbrId);

    /** 설정의 관리자 계정을 관리자·승인으로 맞춘다. 이미 그 상태면 0 을 반환한다. */
    int updateAdmin(@Param("mbrId") String mbrId);

    /** 설정에서 빠진 계정의 관리자 권한을 없앤다. */
    int updateNotAdmin(@Param("mbrId") String mbrId);

    List<MemberSummary> selectList(@Param("status") String status);

    int updateApproval(@Param("mbrId") String mbrId, @Param("status") String status,
            @Param("adminMbrId") String adminMbrId);
}
