package com.encore.team2.config;

import java.net.URI;
import java.time.Duration;
import java.util.regex.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * AI 서버(FastAPI) 접속 설정. 서버를 다른 장비로 옮길 때는 app.fastapi.base-url 과 토큰만 바꾼다.
 * HTTP 는 같은 장비나 사설망 IP 에만 허용한다. 그 밖의 주소는 HTTPS 여야 한다.
 *
 * @since 2026. 12. 31
 */
@ConfigurationProperties(prefix = "app.fastapi")
public record FastApiProperties(URI baseUrl, String internalToken, Duration connectTimeout, Duration readTimeout) {

    // 10/8, 172.16/12, 192.168/16, 127/8, 100.64/10(VPN 에서 쓰는 대역)
    private static final Pattern PRIVATE_IPV4 = Pattern.compile(
            "(10\\.|127\\.|192\\.168\\.|172\\.(1[6-9]|2\\d|3[01])\\.|100\\.(6[4-9]|[7-9]\\d|1[01]\\d|12[0-7])\\.)[\\d.]+");

    public FastApiProperties {
        baseUrl = baseUrl == null ? URI.create("http://127.0.0.1:8000") : baseUrl;
        connectTimeout = connectTimeout == null ? Duration.ofSeconds(3) : connectTimeout;
        readTimeout = readTimeout == null ? Duration.ofSeconds(10) : readTimeout;
        String host = baseUrl.getHost();
        boolean https = "https".equals(baseUrl.getScheme());
        boolean localHttp = "http".equals(baseUrl.getScheme()) && host != null
                && ("localhost".equals(host) || PRIVATE_IPV4.matcher(host).matches());
        if (host == null || baseUrl.getUserInfo() != null || !(https || localHttp)) {
            throw new IllegalArgumentException("app.fastapi.base-url 은 HTTPS 이거나 사설망의 HTTP 주소여야 합니다.");
        }
    }

    /** 내부 토큰이 설정됐는지 */
    public boolean hasToken() {
        return StringUtils.hasText(internalToken);
    }

    // 토큰과 주소가 로그에 남지 않게 한다.
    @Override
    public String toString() {
        return "FastApiProperties[hasToken=" + hasToken() + "]";
    }
}
