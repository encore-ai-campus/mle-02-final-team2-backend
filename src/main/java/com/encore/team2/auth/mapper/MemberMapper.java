package com.encore.team2.auth.mapper;

import com.encore.team2.auth.service.Member;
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
}
