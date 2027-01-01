package com.encore.team2.config;

import java.util.List;
import java.util.Locale;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * 관리자 계정 목록. 값은 저장소 밖 비밀 설정(app.admin.emails)에만 둔다.
 * 이 설정이 권한의 기준이다. 목록에 있으면 로그인할 때 관리자·승인이 되고, 빠지면 일반 권한이 된다.
 *
 * @since 2027. 01. 01
 */
@ConfigurationProperties(prefix = "app.admin")
public record AdminProperties(List<String> emails) {

    public AdminProperties {
        emails = emails == null ? List.of() : emails.stream()
                .filter(StringUtils::hasText)
                .map(email -> email.trim().toLowerCase(Locale.ROOT))
                .toList();
    }

    /** 관리자 이메일인지. 대소문자와 앞뒤 공백은 무시한다. */
    public boolean contains(String email) {
        return email != null && emails.contains(email.trim().toLowerCase(Locale.ROOT));
    }
}
