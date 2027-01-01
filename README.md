# mle-02-final-team2-backend

MLE 2기 최종 프로젝트 2팀의 API 서버 (Java 17, Spring Boot 4). 구글 로그인, 회원 승인, 관리자 OTP 를 처리하고 품목분류 질문을 AI 서버에 중계한다.

## 구조

```mermaid
flowchart LR
    V["Vue 화면<br/>frontend"] -->|REST + 자체 JWT| S["Spring Boot<br/>backend (이 저장소)"]
    S -->|MyBatis| O[("Oracle")]
    S -->|내부 토큰| F["FastAPI<br/>fastapi"]
    F --> L["LLM"]
```

| 저장소 | 역할 |
|---|---|
| mle-02-final-team2-frontend | 화면 (Vue.js) |
| mle-02-final-team2-backend | API, 인증, DB (Spring Boot) |
| mle-02-final-team2-fastapi | AI 서버 (FastAPI). 백엔드만 부른다 |

## 폴더 구조

```
src/main/java/com/encore/team2
  auth/      구글 로그인, 회원, 토큰 발급
  admin/     회원 승인·거절, 관리자 OTP
  trade/     품목분류 질문 중계
  system/    상태 확인
  config/    보안, 트랜잭션, 설정 값
  common/    공통 응답, 예외, 유틸
src/main/resources
  mappers/   MyBatis SQL (XML)
database/oracle/final_team2/   DDL (설명은 폴더의 README)
docs/        주석 가이드
```

기능 패키지 안은 `controller` → `service` → `mapper` 순서로 부른다.

## 로컬 실행

JDK 17 이 필요하다.

```bash
./gradlew build
./gradlew bootRun
```

- 확인: `GET http://localhost:8080/api/health`
- 이클립스(STS)로 가져온 뒤 **Gradle > Refresh Gradle Project** 를 실행한다.
- 비밀 설정: `src/main/resources/application-secret.properties.sample` 을 `<사용자 홈>/.final-team2/application-secret.properties` 로 복사해 채운다. 없으면 DB 없이 뜨고 모든 토큰을 거부한다.
- 로그인에는 `db` 프로파일(DB 접속 정보)과 `app.security.jwt.secret` 이 필요하다. `db` 프로파일이 없으면 로그인 API 는 만들어지지 않는다.
- DB 객체: [database/oracle/final_team2/](database/oracle/final_team2/README.md)

## 환경 변수와 설정 키

값은 저장소에 적지 않는다.

| 이름 | 용도 |
|---|---|
| `TEAM2_SECRET_FILE` | 비밀 설정 파일 위치 (환경 변수, 선택) |
| `spring.profiles.active` | DB 를 쓰려면 `db` |
| `spring.datasource.url`, `.username`, `.password` | Oracle 접속 |
| `spring.datasource.hikari.data-source-properties.oracle.net.tns_admin` | Wallet 폴더 |
| `app.security.jwt.secret` | 토큰 서명 키 (32바이트 이상) |
| `app.security.otp.enc-key` | 관리자 OTP 비밀키 암호화 키 (Base64 32바이트) |
| `app.admin.emails` | 관리자 계정 |
| `app.google.client-id` | 구글 로그인 클라이언트 ID |
| `app.cors.allowed-origins` | 허용할 화면 주소 |
| `app.fastapi.base-url`, `.internal-token` | AI 서버 주소와 내부 토큰 |

## API

| API | 권한 | 설명 |
|---|---|---|
| `GET /api/health` | 누구나 | 상태 확인 |
| `POST /api/auth/google` | 누구나 | 본문 `{"idToken": "..."}`. 토큰 검증 후 `{"accessToken", "expiresIn", "member"}` |
| `GET /api/auth/me` | 로그인 | 내 정보 |
| `POST /api/trade/jobs` | 승인 회원 | 질문 접수 (202) |
| `GET /api/trade/jobs/{jobId}` | 승인 회원 | 본인 작업의 상태와 결과 |
| `GET /api/trade/sources` | 승인 회원 | 근거 자료의 출처 |
| `POST /api/trade/photos` | 승인 회원 | 사진 한 장(`image/jpeg` 본문, 1.5MB 이하)에서 품명·재질·용도 읽기. 저장하지 않음, 회원당 분당 10장 |
| `GET /api/admin/otp` | 관리자 | OTP 등록·확인 여부 |
| `POST /api/admin/otp/setup`, `/confirm`, `/verify` | 관리자 | OTP 등록, 등록 확인, 확인 |
| `GET /api/admin/members?status=` | 관리자 + OTP | 회원 목록. `status` 는 생략, `PENDING`, `APPROVED`, `REJECTED` |
| `POST /api/admin/members/{mbrId}/approve`, `/reject` | 관리자 + OTP | 승인, 거절. 관리자 계정은 바꿀 수 없다(409) |

- 토큰 유효 시간은 1시간(`app.security.jwt.ttl`), OTP 를 확인한 관리자 토큰은 4시간(`app.security.otp.verified-ttl`)이다. 리프레시 토큰은 없다.
- 신규 회원은 `PENDING` 이며 관리자가 승인해야 업무 API 를 쓴다. 승인·권한은 요청마다 DB 에서 확인한다.
- 응답은 `{"requestId", "status": "SUCCESS|ERROR", "data", "error": {"code", "message"}}` 형식이다. `/api/health` 만 감싸지 않는다. 요청 ID 는 응답 헤더 `X-Request-Id` 와 로그에도 남는다.
- 새 API 는 `SecurityConfig` 에 Method 와 경로를 등록해야 호출할 수 있다. 업무 API 는 `.access(members.approved())` 로 등록한다.
- 주석 규칙: [docs/COMMENT_GUIDE.md](docs/COMMENT_GUIDE.md)

## 테스트

```bash
./gradlew test
```

DB 를 쓰는 테스트(`LoginDbTest`)는 `TEAM2_DB_TEST=true` 와 `SPRING_DATASOURCE_*` 환경 변수가 있을 때만 실행한다.

## 배포

배포는 Jenkins 에서 수동으로 실행한다. `main` 에 병합해도 자동으로 배포되지 않는다.
