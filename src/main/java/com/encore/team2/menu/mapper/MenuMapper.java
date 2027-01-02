package com.encore.team2.menu.mapper;

import com.encore.team2.menu.service.Menu;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 메뉴(TCS_MENU) Mapper. SQL 은 resources/mappers/menu/MenuMapper.xml 에 있다.
 *
 * @since 2027. 01. 02
 */
@Mapper
public interface MenuMapper {

    /** 회원의 권한으로 조회할 수 있는 메뉴. 상위 메뉴 다음에 하위 메뉴가 정렬 번호 순으로 온다. */
    List<Menu> selectByMember(@Param("mbrId") String mbrId);
}
