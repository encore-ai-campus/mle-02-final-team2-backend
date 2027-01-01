package com.encore.team2.config;

import com.encore.team2.auth.mapper.MemberMapper;
import com.encore.team2.auth.service.GoogleTokenVerifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 첫 로그인이 기다리지 않게 DB 연결과 구글 공개 키를 시작할 때 미리 준비한다.
 * 실패해도 앱은 뜬다. 그때는 첫 요청이 다시 시도한다. 시작이 늦어지지 않게 별도 스레드에서 한다.
 *
 * @since 2027. 01. 01
 */
@Component
@Profile("db")
public class StartupWarmUp implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(StartupWarmUp.class);

    // 존재하지 않는 회원 ID. 연결을 열고 실제 조회 경로를 한 번 지나가기 위한 값이다.
    private static final String NO_MEMBER = "-";

    private final MemberMapper memberMapper;
    private final GoogleTokenVerifier googleTokenVerifier;

    public StartupWarmUp(MemberMapper memberMapper, GoogleTokenVerifier googleTokenVerifier) {
        this.memberMapper = memberMapper;
        this.googleTokenVerifier = googleTokenVerifier;
    }

    @Override
    public void run(ApplicationArguments args) {
        Thread thread = new Thread(this::warmUp, "startup-warm-up");
        thread.setDaemon(true);
        thread.start();
    }

    void warmUp() {
        step("DB 연결", () -> memberMapper.selectById(NO_MEMBER));
        step("구글 공개 키", googleTokenVerifier::loadPublicKeys);
    }

    private interface Action {
        void run() throws Exception;
    }

    private static void step(String name, Action action) {
        long started = System.nanoTime();
        try {
            action.run();
            log.info("미리 준비 완료: {} {}ms", name, (System.nanoTime() - started) / 1_000_000);
        } catch (Exception e) {
            // 예외 문구에는 접속 정보가 섞일 수 있어 종류만 남긴다.
            log.warn("미리 준비 실패: {} type={}", name, e.getClass().getSimpleName());
        }
    }
}
