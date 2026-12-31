package com.encore.team2.auth.service;

import com.encore.team2.common.exception.ApiException;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 구글 공식 라이브러리로 ID 토큰의 서명, 대상(aud), 만료, 발급자를 검증한다.
 *
 * @since 2026. 12. 31
 */
@Component
public class GoogleTokenVerifier {

    private static final Logger log = LoggerFactory.getLogger(GoogleTokenVerifier.class);

    private final GoogleIdTokenVerifier verifier;

    public GoogleTokenVerifier(@Value("${app.google.client-id:}") String clientId) {
        // 클라이언트 ID 가 없으면 aud 를 확인할 수 없으므로 검증기를 만들지 않는다.
        this.verifier = StringUtils.hasText(clientId)
                ? new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                        .setAudience(List.of(clientId))
                        .setIssuers(List.of("accounts.google.com", "https://accounts.google.com"))
                        .build()
                : null;
    }

    /** 구글 공개 키를 미리 받아 둔다. 받은 키는 검증기가 유효 기간 동안 다시 쓴다. */
    public void loadPublicKeys() throws GeneralSecurityException, IOException {
        if (verifier != null) {
            verifier.getPublicKeysManager().getPublicKeys();
        }
    }

    /** 검증에 성공하면 사용자 정보를 반환하고, 실패하면 401 을 던진다. */
    public GoogleUser verify(String idToken) {
        if (verifier == null) {
            throw unavailable();
        }
        GoogleIdToken token;
        try {
            token = verifier.verify(idToken);
        } catch (IOException e) {
            // 구글 공개 키를 받지 못한 경우. 토큰이 틀린 것과 구분한다.
            log.error("구글 공개 키 조회 실패: {}", e.getClass().getSimpleName());
            throw unavailable();
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw invalid();
        }
        if (token == null) {
            throw invalid();
        }
        GoogleIdToken.Payload payload = token.getPayload();
        if (!StringUtils.hasText(payload.getSubject()) || !StringUtils.hasText(payload.getEmail())
                || !Boolean.TRUE.equals(payload.getEmailVerified())) {
            throw invalid();
        }
        return new GoogleUser(payload.getSubject(), payload.getEmail(), (String) payload.get("name"));
    }

    private static ApiException invalid() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_GOOGLE_TOKEN", "구글 로그인 정보를 확인할 수 없습니다.");
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "로그인을 처리할 수 없습니다.");
    }
}
