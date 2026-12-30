package com.encore.team2.config;

import com.encore.team2.common.response.ErrorResponse;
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
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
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
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;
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

    @Value("${app.security.jwt.jwk-set-uri:}")
    private String jwkSetUri;

    @Value("${app.security.jwt.issuer:}")
    private String issuer;

    @Value("${app.security.jwt.audience:}")
    private String audience;

    @Value("${app.cors.allowed-origins}")
    private List<String> allowedOrigins;

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper objectMapper) throws Exception {
        AuthenticationEntryPoint unauthenticated = (req, res, ex) ->
                write(res, objectMapper, 401, new ErrorResponse("UNAUTHENTICATED", "로그인이 필요합니다."));
        AccessDeniedHandler forbidden = (req, res, ex) ->
                write(res, objectMapper, 403, new ErrorResponse("FORBIDDEN", "접근 권한이 없습니다."));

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
                        // 등록하지 않은 요청: 토큰이 없으면 401, 유효한 토큰이 있어도 403
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth
                        .authenticationEntryPoint(unauthenticated)
                        .jwt(Customizer.withDefaults()));

        return http.build();
    }

    /**
     * JWT 검증기. JWK 주소와 발급자가 설정되지 않았으면 모든 토큰을 거부한다.
     */
    @Bean
    JwtDecoder jwtDecoder() {
        if (!StringUtils.hasText(jwkSetUri) || !StringUtils.hasText(issuer) || !StringUtils.hasText(audience)) {
            log.warn("JWT 설정이 비어 있어 모든 토큰을 거부합니다. app.security.jwt.* 를 설정하세요.");
            return token -> {
                throw new BadJwtException("JWT is not configured");
            };
        }

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(3000); // 3초
        requestFactory.setReadTimeout(3000);    // 3초

        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri)
                .jwsAlgorithm(SignatureAlgorithm.ES256)
                .restOperations(new RestTemplate(requestFactory))
                .build();

        // 기본 시간 검증은 exp 가 없는 토큰을 통과시키므로 exp 존재를 별도로 요구한다.
        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(
                new JwtClaimValidator<Object>(JwtClaimNames.EXP, Objects::nonNull),
                new JwtClaimValidator<String>(JwtClaimNames.SUB, s -> s != null && !s.isBlank()),
                new JwtIssuerValidator(issuer),
                new JwtAudienceValidator(audience)));

        return decoder;
    }

    /** 허용 Origin 은 app.cors.allowed-origins 에서 읽는다. */
    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    private static void write(HttpServletResponse res, ObjectMapper mapper, int status, ErrorResponse body)
            throws IOException {
        res.setStatus(status);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write(mapper.writeValueAsString(body));
    }
}
