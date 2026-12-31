package com.encore.team2.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * AI 서버 설정 등록. 설정이 잘못되면 기동할 때 실패한다.
 *
 * @since 2026. 12. 31
 */
@Configuration
@EnableConfigurationProperties(FastApiProperties.class)
public class FastApiConfig {
}
