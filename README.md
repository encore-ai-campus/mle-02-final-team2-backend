# mle-02-final-team2-backend
최종 프로젝트 백엔드


## 실행

JDK 17 이 필요하다.

```bash
./gradlew build
./gradlew bootRun
```

- 확인: `GET http://localhost:8080/api/health`
- 비밀 설정: `src/main/resources/application-secret.properties.sample` 을 `<사용자 홈>/.final-team2/application-secret.properties` 로 복사해 채운다. 없으면 DB 없이 뜨고 모든 토큰을 거부한다.
- 로그인 토큰 검증에는 아래 두 줄이 필요하다. 공개 주소이며 JWT 시크릿은 쓰지 않는다.

  ```properties
  app.security.jwt.jwk-set-uri=https://jtfbuvzfmeekjbzsahqu.supabase.co/auth/v1/.well-known/jwks.json
  app.security.jwt.issuer=https://jtfbuvzfmeekjbzsahqu.supabase.co/auth/v1
  ```
- 오류 응답은 `{"code": "...", "message": "..."}` 형식이고, 성공 응답은 데이터를 그대로 반환한다.
- 새 API 는 `SecurityConfig` 에 Method 와 경로를 등록해야 호출할 수 있다.
- 주석 규칙: [docs/COMMENT_GUIDE.md](docs/COMMENT_GUIDE.md)
