# mle-02-final-team2-backend
최종 프로젝트 백엔드


## 실행

JDK 17 이 필요하다.

```bash
./gradlew build
./gradlew bootRun
```

- 확인: `GET http://localhost:8080/api/health`
- 이클립스(STS)로 가져온 뒤 **Gradle > Refresh Gradle Project** 를 반드시 실행한다.
- 비밀 설정: `src/main/resources/application-secret.properties.sample` 을 `<사용자 홈>/.final-team2/application-secret.properties` 로 복사해 채운다. 없으면 DB 없이 뜨고 모든 토큰을 거부한다.
- 로그인에는 `db` 프로파일(DB 접속 정보)과 `app.security.jwt.secret` 이 필요하다. `db` 프로파일이 없으면 로그인 API 는 만들어지지 않는다.
- DB 객체: [database/oracle/final_team2/](database/oracle/final_team2/README.md)

## 회원 승인

- 신규 회원은 승인 대기(`PENDING`)로 가입한다. 관리자가 승인(`APPROVED`)하거나 거절(`REJECTED`)한다.
- 승인·권한은 요청마다 DB 에서 확인하므로 다음 요청부터 바로 반영된다.
- 승인되지 않은 회원은 `GET /api/auth/me` 만 쓸 수 있다. 업무 API 는 403 (`APPROVAL_PENDING`, `APPROVAL_REJECTED`) 이다.
- 관리자는 비밀 설정 `app.admin.emails` 로 정한다. 이메일은 저장소에 적지 않는다.

| 관리자 API | 설명 |
|---|---|
| `GET /api/admin/members?status=` | 회원 목록. `status` 는 생략, `PENDING`, `APPROVED`, `REJECTED` |
| `POST /api/admin/members/{mbrId}/approve` | 승인 |
| `POST /api/admin/members/{mbrId}/reject` | 거절. 관리자 계정은 바꿀 수 없다(409) |

## 로그인

| API | 설명 |
|---|---|
| `POST /api/auth/google` | 본문 `{"idToken": "..."}`. 구글 ID 토큰을 검증하고 회원을 조회·가입한 뒤 `{"accessToken", "expiresIn", "member"}` 를 반환한다. |
| `GET /api/auth/me` | `Authorization: Bearer <accessToken>` 으로 내 정보를 조회한다. |

토큰 유효 시간은 1시간(`app.security.jwt.ttl`)이고 리프레시 토큰은 없다. 서버는 발급한 토큰을 폐기하지 않는다.

- 응답은 `{"requestId", "status": "SUCCESS|ERROR", "data", "error": {"code", "message"}}` 형식이다. `/api/health` 만 감싸지 않는다. 컨트롤러는 데이터만 반환한다. 요청 ID 는 응답 헤더 `X-Request-Id` 와 로그에도 남는다.
- 새 API 는 `SecurityConfig` 에 Method 와 경로를 등록해야 호출할 수 있다. 업무 API 는 `.access(members.approved())` 로 등록한다.
- 주석 규칙: [docs/COMMENT_GUIDE.md](docs/COMMENT_GUIDE.md)
