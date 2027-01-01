# mle-02-final-team2-backend

한국으로 수입할 물건의 품목번호(HS 코드)를 찾아보도록 돕는 서비스의 **API 서버**예요. MLE 2기 최종 프로젝트 2팀이 만들었어요. (Java 17, Spring Boot 4)

이 서버는 "누가 쓸 수 있는지"를 정해요. 구글 로그인, 관리자의 회원 승인, 관리자 OTP 를 처리하고, 승인된 회원의 질문과 사진만 AI 서버에 전달해요. 답은 참고용이고 품목번호를 확정하지 않아요.

## 세 저장소는 이렇게 이어져요

```mermaid
flowchart LR
    U(["사용자"]) --> V["frontend<br/>Vue 화면"]
    V -->|"REST + 로그인 토큰"| S["backend<br/>Spring Boot"]
    S -->|"회원 정보"| O[("Oracle")]
    S -->|"내부 토큰"| F["fastapi<br/>AI 서버"]
    F -->|"근거 검색"| D[("Oracle / Neo4j")]
    F -->|"답변 생성"| L["LLM"]
```

| 저장소 | 하는 일 |
|---|---|
| [frontend](https://github.com/encore-ai-campus/mle-02-final-team2-frontend) | 화면. 로그인, 질문, 사진, 번호 고르기, 관리자 화면 |
| [backend](https://github.com/encore-ai-campus/mle-02-final-team2-backend) | 로그인과 권한 확인, 회원 DB, 질문·사진을 AI 서버에 전달 |
| [fastapi](https://github.com/encore-ai-campus/mle-02-final-team2-fastapi) | 근거 검색, LLM 으로 답 만들기, 사진 읽기 |

화면은 backend 만 부르고, fastapi 는 backend 만 불러요.

## 질문 하나가 지나가는 길

답을 만드는 데 시간이 걸려서, 먼저 접수 번호를 받고 끝날 때까지 2초마다 물어봐요.

```mermaid
sequenceDiagram
    participant V as Vue 화면
    participant S as Spring Boot
    participant F as FastAPI
    participant L as LLM
    V->>S: 질문 보내기
    S->>S: 승인 회원인지 확인
    S->>F: 질문 전달
    F-->>S: 접수 번호 (jobId)
    S-->>V: 접수 번호
    F->>F: 근거 검색
    F->>L: 근거를 주고 답 요청
    L-->>F: 답
    loop 끝날 때까지
        V->>S: 끝났나요?
        S->>F: 상태 확인
        F-->>S: 진행 단계 또는 결과
        S-->>V: 진행 단계 또는 결과
    end
```

## 핵심 흐름

### 로그인과 회원 승인

1. 화면이 구글에서 ID 토큰을 받아 `POST /api/auth/google` 로 보내요.
2. 이 서버가 토큰을 검증하고, 처음 온 사람이면 `PENDING`(승인 대기) 회원으로 등록해요.
3. 이 서버의 로그인 토큰(JWT, 1시간)을 돌려줘요. 그 뒤 요청은 이 토큰으로 확인해요.
4. 관리자가 승인해야 질문할 수 있어요. 승인 여부는 **요청마다 DB 에서** 확인해서, 거절하면 바로 반영돼요.

관리자 계정은 설정(`app.admin.emails`)이 기준이에요.

### 관리자 OTP

관리자는 로그인에 더해 인증 앱의 6자리 코드를 확인해야 회원 관리를 할 수 있어요.

1. 처음이면 QR 로 등록하고, 복구 코드 10개를 받아요(한 번만 보여 줘요).
2. 코드를 확인하면 4시간짜리 토큰으로 바꿔 줘요.
3. 5번 틀리면 잠겨요.

### 질문·트리·근거

- 작업 번호는 **만든 회원만** 조회할 수 있어요. 남의 번호는 "없는 작업"으로 답해요.
- 번호 고르기 트리와 근거는 AI 서버가 만들고, 이 서버는 그대로 전달해요.
- 작업 소유 기록은 메모리에 있어요. 서버를 다시 시작하면 다시 질문해야 해요.
- AI 서버의 오류는 화면에 보여 줄 문구로 바꿔요. 내부 주소와 토큰은 로그에 남기지 않아요.

### 사진

사진 한 장(JPEG, 1.5MB 이하)을 받아 AI 서버에 넘겨요. **저장하지 않고** 로그에도 남기지 않아요. 회원당 1분에 10장까지예요.

## 폴더 구조와 주요 파일

```
src/main/java/com/encore/team2/
  auth/      구글 로그인, 회원, 토큰 발급
  admin/     회원 승인·거절, 관리자 OTP
  trade/     질문·사진을 AI 서버에 전달
  system/    상태 확인
  config/    보안, 트랜잭션, 설정 값
  common/    공통 응답, 예외, 유틸
src/main/resources/mappers/     SQL (MyBatis XML)
src/test/                       테스트
database/oracle/final_team2/    테이블 만드는 SQL
docs/                           주석 가이드
```

| 먼저 볼 파일 | 내용 |
|---|---|
| `config/SecurityConfig.java` | 어떤 API 를 누가 부를 수 있는지 |
| `config/MemberAccess.java` | 승인·관리자·OTP 확인 |
| `auth/service/AuthService.java` | 로그인하면 일어나는 일 |
| `trade/service/FastApiClient.java` | AI 서버 호출과 오류 바꾸기 |

기능 폴더 안에서는 `controller`(요청 받기) → `service`(판단) → `mapper`(DB) 순서로 불러요.

## API

| API | 누가 | 하는 일 |
|---|---|---|
| `GET /api/health` | 누구나 | 상태 확인 |
| `POST /api/auth/google` | 누구나 | 구글 ID 토큰으로 로그인 |
| `GET /api/auth/me` | 로그인 | 내 정보 |
| `POST /api/trade/jobs` | 승인 회원 | 질문 접수 (202) |
| `GET /api/trade/jobs/{jobId}` | 승인 회원 | 내 작업의 상태와 결과 |
| `GET /api/trade/sources` | 승인 회원 | 근거 자료의 출처 |
| `POST /api/trade/photos` | 승인 회원 | 사진에서 품명·재질·용도 읽기 |
| `GET /api/admin/otp` | 관리자 | OTP 등록·확인 여부 |
| `POST /api/admin/otp/setup`, `/confirm`, `/verify` | 관리자 | OTP 등록, 등록 확인, 확인 |
| `GET /api/admin/members` | 관리자 + OTP | 회원 목록 |
| `POST /api/admin/members/{mbrId}/approve`, `/reject` | 관리자 + OTP | 승인, 거절 (관리자 계정은 바꿀 수 없어요) |

응답은 `{"requestId", "status", "data", "error"}` 모양이에요. `/api/health` 만 예외예요.

## 로컬에서 실행하기

JDK 17 이 필요해요.

```bash
./gradlew bootRun
# 확인: http://localhost:8080/api/health
```

- 설정 파일 없이도 서버는 떠요. 다만 로그인 API 가 없고 모든 토큰을 거부해요.
- 로그인까지 하려면 `src/main/resources/application-secret.properties.sample` 을 `<사용자 홈>/.final-team2/application-secret.properties` 로 복사해 채우고, Oracle 에 [테이블](database/oracle/final_team2/README.md)을 만들어요.
- 이클립스(STS)로 가져왔다면 **Gradle > Refresh Gradle Project** 를 먼저 해요.

## 설정 이름

아래는 **예시 값**이에요. 실제 값은 저장소에 적지 않아요.

| 이름 | 예시 | 용도 |
|---|---|---|
| `TEAM2_SECRET_FILE` (환경 변수) | `/path/to/secret.properties` | 비밀 설정 파일 위치 (선택) |
| `spring.profiles.active` | `db` | DB 를 쓸 때 |
| `spring.datasource.url` / `username` / `password` | `jdbc:oracle:thin:@<접속 이름>` / `<계정>` / `<비밀번호>` | Oracle 접속 |
| `spring.datasource.hikari.data-source-properties.oracle.net.tns_admin` | `/path/to/wallet` | Wallet 폴더 |
| `app.security.jwt.secret` | `<32바이트 이상 임의 문자열>` | 로그인 토큰 서명 |
| `app.security.otp.enc-key` | `<Base64 32바이트>` | OTP 비밀키 암호화 |
| `app.admin.emails` | `admin@example.com` | 관리자 계정 |
| `app.google.client-id` | `<클라이언트 ID>` | 구글 로그인 |
| `app.cors.allowed-origins` | `http://localhost:5173` | 허용할 화면 주소 |
| `app.fastapi.base-url` | `http://127.0.0.1:8000` | AI 서버 주소 |
| `app.fastapi.internal-token` | `<32바이트 이상 임의 문자열>` | AI 서버와 같은 값 |

## 테스트

```bash
./gradlew test
```

AI 서버와 DB 없이 돌아요. DB 가 필요한 `LoginDbTest` 는 `TEAM2_DB_TEST=true` 와 `SPRING_DATASOURCE_*` 환경 변수가 있을 때만 실행해요.

## 말 풀이

| 말 | 뜻 |
|---|---|
| HS 코드(품목번호) | 수입 물건에 붙이는 번호. 한국은 10자리를 써요 |
| ID 토큰 | 구글이 "이 사람이 맞다"고 서명해 준 값 |
| JWT | 이 서버가 발급하는 로그인 증표 |
| 승인 회원 | 관리자가 승인한 회원 |
| OTP | 인증 앱이 30초마다 바꿔 보여 주는 6자리 코드 |
| 내부 토큰 | backend 와 fastapi 만 아는 값 |

## 개발 규칙

새 API 는 `SecurityConfig` 에 등록해야 부를 수 있어요. 주석은 [주석 가이드](docs/COMMENT_GUIDE.md)를 따라요.

## 배포

배포는 관리자가 Jenkins 로 수동 배포해요.
