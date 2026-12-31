package com.encore.team2.auth.service;

/**
 * 검증을 마친 구글 ID 토큰의 사용자 정보.
 *
 * @since 2026. 12. 31
 */
public record GoogleUser(String sub, String email, String name) {
}
