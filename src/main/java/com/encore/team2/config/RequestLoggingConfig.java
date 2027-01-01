package com.encore.team2.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.filter.CommonsRequestLoggingFilter;

/**
 * 요청 로그. 개인정보가 남지 않도록 쿼리 문자열, 본문, 헤더는 기록하지 않는다.
 *
 * @since 2026. 12. 30
 */
@Configuration
public class RequestLoggingConfig {

    /** Method 와 경로만 남기는 요청 로그 */
    @Bean
    public CommonsRequestLoggingFilter requestLoggingFilter() {
        CommonsRequestLoggingFilter filter = new CommonsRequestLoggingFilter();
        filter.setIncludeClientInfo(false);
        filter.setIncludeQueryString(false);
        filter.setIncludePayload(false);
        filter.setIncludeHeaders(false);
        filter.setAfterMessagePrefix("[REQUEST DATA] ");
        return filter;
    }
}
