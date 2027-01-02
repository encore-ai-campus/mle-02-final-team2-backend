package com.encore.team2.menu.service;

import com.encore.team2.menu.mapper.MenuMapper;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * 로그인한 회원에게 보여 줄 메뉴 조회. 화면 표시용이며 API 차단은 SecurityConfig 가 한다.
 *
 * @since 2027. 01. 02
 */
@Service
@Profile("db")
public class MenuService {

    private final MenuMapper menuMapper;

    public MenuService(MenuMapper menuMapper) {
        this.menuMapper = menuMapper;
    }

    /** 회원이 볼 수 있는 메뉴. 없으면 빈 목록 */
    public List<Menu> selectMenus(String mbrId) {
        return menuMapper.selectByMember(mbrId);
    }
}
