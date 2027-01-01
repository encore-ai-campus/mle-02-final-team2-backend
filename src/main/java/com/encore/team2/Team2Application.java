package com.encore.team2;

import org.springframework.boot.SpringApplication;
import com.encore.team2.config.AdminProperties;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * 백엔드 애플리케이션 시작점.
 *
 * @since 2026. 12. 30
 */
@SpringBootApplication
@EnableConfigurationProperties(AdminProperties.class)
public class Team2Application {

    /** 서버를 시작한다. */
    public static void main(String[] args) {
        SpringApplication.run(Team2Application.class, args);
    }
}
