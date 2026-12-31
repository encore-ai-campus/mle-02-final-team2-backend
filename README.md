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
- 로그인에는 `db` 프로파일(DB 접속 정보)과 `app.security.jwt.secret` 이 필요하다. `db` 프로파일이 없으면 로그인 API 는 만들어지지 않는다.
- DB 객체: [database/oracle/final_team2/](database/oracle/final_team2/README.md)

## 로그인

| API | 설명 |
|---|---|
| `POST /api/auth/google` | 본문 `{"idToken": "..."}`. 구글 ID 토큰을 검증하고 회원을 조회·가입한 뒤 `{"accessToken", "expiresIn", "member"}` 를 반환한다. |
| `GET /api/auth/me` | `Authorization: Bearer <accessToken>` 으로 내 정보를 조회한다. |

토큰 유효 시간은 1시간(`app.security.jwt.ttl`)이고 리프레시 토큰은 없다. 서버는 발급한 토큰을 폐기하지 않는다.

- 응답은 `{"requestId", "status": "SUCCESS|ERROR", "data", "error": {"code", "message"}}` 형식이다. `/api/health` 만 감싸지 않는다. 컨트롤러는 데이터만 반환한다. 요청 ID 는 응답 헤더 `X-Request-Id` 와 로그에도 남는다.
- 새 API 는 `SecurityConfig` 에 Method 와 경로를 등록해야 호출할 수 있다.
- 주석 규칙: [docs/COMMENT_GUIDE.md](docs/COMMENT_GUIDE.md)
