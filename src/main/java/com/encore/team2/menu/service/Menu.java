package com.encore.team2.menu.service;

/**
 * 메뉴 한 건. MyBatis 가 생성자 순서로 채우므로 SELECT 컬럼 순서를 맞춘다.
 *
 * @param parentMenuId 상위 메뉴 ID. 최상위면 null
 * @param menuUrl      화면 경로. 묶음 메뉴면 null
 * @since 2027. 01. 02
 */
public record Menu(String menuId, String parentMenuId, String menuNm, String menuUrl, int sortNo) {
}
