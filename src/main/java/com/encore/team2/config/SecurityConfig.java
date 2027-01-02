package com.encore.team2.config;

import com.encore.team2.common.response.ApiResponse;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.ObjectMapper;

/**
 * 인증·인가와 CORS 정책.
 * 등록한 API만 열고 나머지는 모두 차단한다. 새 API를 추가하면 여기에 Method와 경로를 함께 등록한다.
 *
 * @since 2026. 12. 30
 */
@Configuration
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    @Value("${app.cors.allowed-origins}")
    private List<String> allowedOrigins;

    /** API 별 접근 권한과 401·403 응답을 정한다. */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper objectMapper, MemberAccess members)
            throws Exception {
        AuthenticationEntryPoint unauthenticated = (req, res, ex) ->
                write(res, objectMapper, 401, ApiResponse.error("UNAUTHENTICATED", "로그인이 필요합니다."));
        AccessDeniedHandler forbidden = (req, res, ex) -> {
            Object code = req.getAttribute(MemberAccess.DENIED_CODE);
            write(res, objectMapper, 403, code == null
                    ? ApiResponse.error("FORBIDDEN", "접근 권한이 없습니다.")
                    : ApiResponse.error(code.toString(), deniedMessage(code.toString())));
        };

        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                // 토큰 기반 REST API 이므로 CSRF 와 세션을 쓰지 않는다.
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e.authenticationEntryPoint(unauthenticated).accessDeniedHandler(forbidden))
                .authorizeHttpRequests(auth -> auth
                        // CORS 사전 요청
                        .requestMatchers(CorsUtils::isPreFlightRequest).permitAll()
                        // 오류 응답을 만들기 위한 내부 전달
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // 공개 API: 서버 상태 확인
                        .requestMatchers(HttpMethod.GET, "/api/health").permitAll()
                        // 로그인: 구글 ID 토큰을 받아 자체 토큰을 발급
                        .requestMatchers(HttpMethod.POST, "/api/auth/google").permitAll()
                        // 승인 대기·거절 회원도 자신의 상태는 확인할 수 있다.
                        .requestMatchers(HttpMethod.GET, "/api/auth/me").authenticated()
                        // 메뉴 목록: 승인된 회원만
                        .requestMatchers(HttpMethod.GET, "/api/menus").access(members.approved())
                        // 관리자 OTP 등록·확인: OTP 전에 불러야 하므로 관리자 여부만 확인한다.
                        .requestMatchers(HttpMethod.GET, "/api/admin/otp").access(members.adminWithoutOtp())
                        .requestMatchers(HttpMethod.POST, "/api/admin/otp/setup", "/api/admin/otp/confirm",
                                "/api/admin/otp/verify").access(members.adminWithoutOtp())
                        // 관리자 회원 관리
                        .requestMatchers(HttpMethod.GET, "/api/admin/members").access(members.admin())
                        .requestMatchers(HttpMethod.POST, "/api/admin/members/*/approve",
                                "/api/admin/members/*/reject").access(members.admin())
                        // 품목분류 질문: 승인된 회원만
                        .requestMatchers(HttpMethod.POST, "/api/trade/jobs", "/api/trade/photos").access(members.approved())
                        .requestMatchers(HttpMethod.GET, "/api/trade/jobs/*", "/api/trade/sources")
                        .access(members.approved())
                        // 게시판: 승인된 회원만. 작성자·관리자 확인은 BoardService 가 한다.
                        .requestMatchers(HttpMethod.GET, "/api/boards", "/api/boards/*/pages", "/api/boards/*/pages/*",
                                "/api/boards/*/pages/*/versions", "/api/boards/*/pages/*/versions/*",
                                "/api/boards/*/pages/*/comments").access(members.approved())
                        .requestMatchers(HttpMethod.POST, "/api/boards/*/pages", "/api/boards/*/pages/*/views",
                                "/api/boards/*/pages/*/restore", "/api/boards/*/pages/*/comments")
                        .access(members.approved())
                        .requestMatchers(HttpMethod.PUT, "/api/boards/*/pages/*", "/api/boards/*/pages/*/position")
                        .access(members.approved())
                        .requestMatchers(HttpMethod.DELETE, "/api/boards/*/pages/*", "/api/boards/*/pages/*/comments/*",
                                "/api/boards/*/pages/*/permanent")
                        .access(members.approved())
                        // 게시판 첨부: 삭제 권한(올린 사람·관리자)은 BoardAttachService 가 확인한다.
                        .requestMatchers(HttpMethod.GET, "/api/boards/*/pages/*/attachments",
                                "/api/boards/*/pages/*/attachments/*").access(members.approved())
                        .requestMatchers(HttpMethod.POST, "/api/boards/*/pages/*/attachments").access(members.approved())
                        .requestMatchers(HttpMethod.DELETE, "/api/boards/*/pages/*/attachments/*")
                        .access(members.approved())
                        // 업무 API 를 추가할 때는 .access(members.approved()) 로 등록한다.
                        // 등록하지 않은 요청: 토큰이 없으면 401, 유효한 토큰이 있어도 403
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth
                        .authenticationEntryPoint(unauthenticated)
                        .accessDeniedHandler(forbidden)
                        .jwt(Customizer.withDefaults()));

        return http.build();
    }

    /**
     * 자체 토큰 검증기. 서명 키가 없거나 짧으면 모든 토큰을 거부한다.
     */
    @Bean
    JwtDecoder jwtDecoder(JwtProperties properties) {
        if (!properties.isConfigured()) {
            log.warn("JWT 서명 키가 없거나 32바이트보다 짧아 모든 토큰을 거부합니다. app.security.jwt.secret 을 설정하세요.");
            return token -> {
                throw new BadJwtException("JWT is not configured");
            };
        }

        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(properties.key())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        // 기본 시간 검증은 exp 가 없는 토큰을 통과시키므로 exp 존재를 별도로 요구한다.
        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(
                new JwtClaimValidator<Object>(JwtClaimNames.EXP, Objects::nonNull),
                new JwtClaimValidator<String>(JwtClaimNames.SUB, s -> s != null && !s.isBlank()),
                new JwtIssuerValidator(JwtProperties.ISSUER),
                new JwtAudienceValidator(JwtProperties.AUDIENCE)));

        return decoder;
    }

    /** 허용 Origin 은 app.cors.allowed-origins 에서 읽는다. */
    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setExposedHeaders(List.of(RequestIdFilter.HEADER));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    /** 거부 코드에 맞는 사용자 문구 */
    private static String deniedMessage(String code) {
        return switch (code) {
            case "OTP_SETUP_REQUIRED" -> "OTP 등록이 필요합니다.";
            case "OTP_REQUIRED" -> "OTP 확인이 필요합니다.";
            case "OTP_UNAVAILABLE" -> "OTP 를 지금 쓸 수 없습니다.";
            default -> "관리자 승인이 필요합니다.";
        };
    }

    /** 필터 단계의 오류를 공통 응답 JSON 으로 쓴다. 컨트롤러를 거치지 않아 직접 쓴다. */
    private static void write(HttpServletResponse res, ObjectMapper mapper, int status, ApiResponse<Void> body)
            throws IOException {
        res.setStatus(status);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write(mapper.writeValueAsString(body));
    }
}
