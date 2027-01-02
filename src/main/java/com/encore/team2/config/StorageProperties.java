package com.encore.team2.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * 첨부 저장소(Object Storage) 설정.
 *
 * @param parUrl 버킷의 사전 인증 요청 주소. 이 주소를 알면 버킷을 읽고 쓸 수 있어 비밀 설정에만 두고 로그에 남기지 않는다.
 *               비어 있으면 첨부 기능만 쓸 수 없다.
 * @since 2027. 01. 02
 */
@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(String parUrl) {

    public StorageProperties {
        parUrl = parUrl == null ? "" : parUrl.trim();
        if (!parUrl.isEmpty() && !parUrl.endsWith("/")) {
            parUrl = parUrl + "/";
        }
    }

    public boolean enabled() {
        return StringUtils.hasText(parUrl);
    }

    /** 설정 값이 로그에 찍히지 않게 주소를 뺀다. */
    @Override
    public String toString() {
        return "StorageProperties[enabled=" + enabled() + "]";
    }
}
