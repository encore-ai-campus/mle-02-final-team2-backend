package com.encore.team2.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

/**
 * 외부 비밀 설정이 빠졌으면 DataSource를 만들기 전에 기동을 중단한다.
 * DB 프로파일(db)에서만 검사한다.
 * 오류 메시지에는 키 이름과 비밀 설정 파일 위치만 담고 설정값은 담지 않는다.
 *
 * @since 2026. 12. 31
 */
@Configuration(proxyBeanMethods = false)
@Profile("db")
public class SecretConfigCheck {

    private static final List<String> REQUIRED_KEYS = List.of(
            "spring.datasource.url",
            "spring.datasource.username",
            "spring.datasource.password");

    private static final String WALLET_KEY =
            "spring.datasource.hikari.data-source-properties.oracle.net.tns_admin";

    /** DataSource 빈을 만들기 전에 실행되도록 BeanFactoryPostProcessor 로 검사한다. */
    @Bean
    static BeanFactoryPostProcessor secretConfigValidator(Environment environment) {
        return beanFactory -> validate(environment);
    }

    /** 필수 키와 Wallet 폴더를 확인하고, 문제가 있으면 IllegalStateException. */
    static void validate(Environment environment) {
        List<String> missing = new ArrayList<>(REQUIRED_KEYS.stream()
                .filter(key -> !StringUtils.hasText(environment.getProperty(key)))
                .toList());
        String wallet = environment.getProperty(WALLET_KEY);
        boolean walletNotFound = StringUtils.hasText(wallet) && !Files.isDirectory(Path.of(wallet.trim()));

        if (missing.isEmpty() && !walletNotFound) {
            return;
        }

        String secretFile = environment.getProperty("app.secret-file", "");
        boolean fileExists = StringUtils.hasText(secretFile) && Files.isRegularFile(Path.of(secretFile));

        StringBuilder message = new StringBuilder("외부 비밀 설정이 올바르지 않아 서버를 시작할 수 없습니다.")
                .append("\n - 비밀 설정 파일: ").append(secretFile)
                .append(fileExists ? " (있음)" : " (없음)");
        if (!missing.isEmpty()) {
            message.append("\n - 누락되었거나 비어 있는 키: ").append(String.join(", ", missing));
        }
        if (walletNotFound) {
            message.append("\n - Wallet 폴더를 찾을 수 없습니다. 이 PC의 경로로 설정했는지 확인하세요: ").append(WALLET_KEY);
        }
        message.append("\n - 해결: 위 위치에 파일을 두거나 환경 변수 TEAM2_SECRET_FILE 에 파일 경로를 지정하세요.");
        throw new IllegalStateException(message.toString());
    }
}
