package com.encore.team2.menu.controller;

import com.encore.team2.menu.service.Menu;
import com.encore.team2.menu.service.MenuService;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 메뉴 API. 승인된 회원인지는 SecurityConfig 에서 확인한다.
 *
 * @since 2027. 01. 02
 */
@RestController
@Profile("db")
public class MenuController {

    private final MenuService menuService;

    public MenuController(MenuService menuService) {
        this.menuService = menuService;
    }

    /** GET /api/menus — 로그인한 회원이 볼 수 있는 메뉴 */
    @GetMapping("/api/menus")
    public List<Menu> menus(@AuthenticationPrincipal Jwt jwt) {
        return menuService.selectMenus(jwt.getSubject());
    }
}
