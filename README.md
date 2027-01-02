# mle-02-final-team2-backend

한국으로 수입할 물건의 품목번호(HS 코드, 수입 물건의 종류를 나타내는 번호)를 찾아보도록 돕는 서비스의 **API 서버**입니다. API 서버는 화면의 요청을 받아 처리하고 결과를 돌려주는 프로그램입니다. MLE 2기 최종 프로젝트 2팀이 만들었습니다. (Java 17, Spring Boot 4)

이 서버는 "누가 쓸 수 있는지"를 정합니다. 구글 로그인, 관리자의 회원 승인, 관리자 OTP(인증 앱의 일회용 코드)를 처리하고, 승인된 회원의 질문과 사진만 AI 서버(근거를 찾아 답을 만드는 서버)에 전달합니다. 답은 참고용이며 품목번호를 확정하지 않습니다.

## 세 저장소의 연결

서비스는 화면, API 서버, AI 서버 세 저장소로 나뉘어 있습니다. 아래 그림은 사용자의 요청이 어느 순서로 전달되는지 보여 줍니다.

```mermaid
flowchart LR
    U(["사용자"]) --> V["frontend<br/>Vue 화면"]
    V -->|"REST + 로그인 토큰"| S["backend<br/>Spring Boot"]
    S -->|"회원 정보"| O[("Oracle")]
    S -->|"내부 토큰"| F["fastapi<br/>AI 서버"]
    F -->|"근거 검색"| D[("Oracle / Neo4j")]
    F -->|"답변 생성"| L["LLM"]
```

그림에 나오는 말은 다음과 같습니다.

- **Vue, Spring Boot, FastAPI**: 각각 화면, API 서버, AI 서버를 만드는 데 쓴 개발 도구(프레임워크)입니다.
- **REST**: 웹 주소로 요청을 보내고 데이터를 받는 방식입니다.
- **토큰**: 요청을 보낸 쪽이 누구인지 확인하는 문자열입니다.
- **Oracle, Neo4j**: 데이터베이스(DB)입니다. Oracle 은 표 형태로, Neo4j 는 자료끼리의 연결 형태로 저장합니다.
- **LLM**: 글을 읽고 답을 쓰는 AI 모델입니다.

각 저장소가 맡은 일은 아래 표와 같습니다. 이 문서는 두 번째 줄의 backend 를 설명합니다.

| 저장소 | 하는 일 |
|---|---|
| [frontend](https://github.com/encore-ai-campus/mle-02-final-team2-frontend) | 화면. 로그인, 질문, 사진, 번호 고르기, 관리자 화면 |
| [backend](https://github.com/encore-ai-campus/mle-02-final-team2-backend) | 로그인과 권한 확인, 회원 DB, 질문·사진을 AI 서버에 전달 |
| [fastapi](https://github.com/encore-ai-campus/mle-02-final-team2-fastapi) | 근거 검색, LLM 으로 답 만들기, 사진 읽기 |

화면은 backend 만 부르고, fastapi 는 backend 만 부릅니다. 로그인과 권한 확인을 backend 한 곳에서 처리하기 위해서입니다.

## 질문 하나가 지나가는 길

답을 만드는 데에는 시간이 걸립니다. 그래서 요청 하나를 오래 붙잡아 두지 않고, 먼저 접수 번호를 받은 뒤 끝날 때까지 2초마다 상태를 확인합니다.

```mermaid
sequenceDiagram
    participant V as Vue 화면
    participant S as Spring Boot
    participant F as FastAPI
    participant L as LLM
    V->>S: 질문을 보냅니다
    S->>S: 승인 회원인지 확인합니다
    S->>F: 질문을 전달합니다
    F-->>S: 접수 번호(jobId)를 줍니다
    S-->>V: 접수 번호를 줍니다
    F->>F: 근거를 검색합니다
    F->>L: 근거를 주고 답을 요청합니다
    L-->>F: 답을 줍니다
    loop 끝날 때까지
        V->>S: 끝났는지 묻습니다
        S->>F: 상태를 확인합니다
        F-->>S: 진행 단계 또는 결과를 줍니다
        S-->>V: 진행 단계 또는 결과를 줍니다
    end
```

## 핵심 흐름

### 로그인과 회원 승인

1. 화면이 구글에서 ID 토큰(구글이 "이 사람이 맞다"고 서명해 준 값)을 받아 `POST /api/auth/google` 로 보냅니다. 비밀번호를 이 서비스가 직접 관리하지 않기 위해서입니다.
2. 이 서버가 토큰의 서명, 대상, 만료, 발급자를 검증합니다. 화면이 보낸 값은 위조될 수 있으므로 서버에서 다시 확인해야 합니다.
3. 처음 온 사람이면 `PENDING`(승인 대기) 회원으로 등록합니다. 로그인만으로 질문 기능이 열리지 않게 하기 위해서입니다.
4. 이 서버의 로그인 토큰인 JWT(서버가 서명한 로그인 증표, 1시간)를 돌려줍니다. 이후 요청마다 구글에 다시 묻지 않기 위해서입니다.
5. 관리자가 회원을 승인합니다. 누가 질문 기능을 쓸지 팀이 정할 수 있게 하기 위해서입니다.
6. 질문할 때마다 승인 여부를 **DB 에서** 확인합니다. 승인 여부를 토큰에 담지 않았으므로, 거절하면 토큰이 남아 있어도 다음 요청부터 막힙니다.

### 관리자 OTP

1. 관리자가 처음이면 QR 코드로 인증 앱에 등록합니다. 로그인 계정이 도용되어도 회원 관리까지 열리지 않게 하기 위해서입니다.
2. 6자리 코드를 한 번 확인합니다. 인증 앱이 제대로 등록되었는지 확인해야 합니다.
3. 복구 코드 10개를 받습니다. 휴대폰을 잃어버렸을 때 들어올 방법이 필요하며, 이 코드는 한 번만 보여 줍니다.
4. 이후에는 코드를 확인하면 4시간짜리 토큰으로 바꿔 줍니다. 회원 관리를 할 때마다 코드를 다시 넣지 않아도 되게 하기 위해서입니다.
5. 5번 틀리면 5분 동안 잠급니다. 코드를 마구 대입하는 것을 막기 위해서입니다.

### 질문·트리·근거

1. 승인 회원의 질문을 접수합니다. LLM 을 쓰는 기능은 승인된 사람에게만 열어야 합니다.
2. 질문 글자 수와 선택 값 수를 확인합니다. AI 서버가 거절할 값을 미리 걸러 내기 위해서입니다.
3. AI 서버에 전달하고 작업 번호를 받습니다. 답을 만드는 동안 연결을 붙잡지 않기 위해서입니다.
4. 작업 번호를 만든 회원을 기록합니다. AI 서버는 번호만 알면 결과를 주므로 이 서버에서 주인을 확인해야 합니다.
5. 상태를 물으면 주인인지 확인하고 전달합니다. 남의 번호는 "없는 작업"으로 답해 작업이 있는지도 알리지 않습니다.
6. 결과의 트리(번호를 단계별로 펼치는 목록)와 근거(답의 바탕이 된 자료)를 그대로 전달합니다. 형식을 AI 서버가 정하므로 두 곳에서 따로 관리하지 않기 위해서입니다.

작업의 주인 기록은 메모리에 있습니다. 서버를 다시 시작하면 사라지므로 다시 질문해야 합니다.

### 사진

1. 회원당 1분에 10장까지만 받습니다. 한 사람이 서버를 독차지하지 않게 하기 위해서입니다.
2. 사진 한 장(JPEG, 1.5MB 이하)인지 확인합니다. 서버의 메모리가 작아 크기를 제한해야 합니다.
3. 동시에 두 장까지만 메모리에 두고 AI 서버에 넘깁니다. 메모리가 모자라 서버가 멈추는 것을 막기 위해서입니다.
4. 읽은 결과를 돌려줍니다. 사진에는 개인 정보가 담길 수 있어 **저장하지 않고** 로그에도 남기지 않습니다.

## 폴더 구조

패키지(관련 코드를 모은 폴더)를 기능별로 나누었습니다. 아래는 전체 모습이고, 이어서 패키지를 하나씩 설명합니다. 그림의 SQL 은 데이터베이스에 저장이나 조회를 시키는 언어입니다.

```
src/main/java/com/encore/team2/
  auth/      구글 로그인, 회원, 토큰 발급
  admin/     회원 승인·거절, 관리자 OTP
  menu/      권한에 따른 메뉴 조회
  trade/     질문·사진을 AI 서버에 전달
  board/     위키형 게시판
  system/    상태 확인
  config/    보안, 트랜잭션, 설정 값
  common/    공통 응답, 예외, 유틸
src/main/resources/             설정 파일, SQL (MyBatis XML)
src/test/                       테스트
deploy/nginx/                   웹 서버 로그 설정
docs/                           주석 가이드
```

패키지 안에서 자주 보이는 이름은 다음과 같습니다.

- `controller`: 요청을 받고 응답을 돌려줍니다.
- `service`: 판단과 처리 순서를 맡습니다.
- `mapper`: DB 를 읽고 씁니다. MyBatis(SQL 을 XML 에 적고 Java 와 연결하는 도구)를 씁니다.

### auth: 로그인과 회원

구글 ID 토큰을 확인하고, 회원을 등록하거나 찾고, 이 서버의 토큰을 발급합니다.

| 파일 | 역할 |
|---|---|
| `controller/AuthController.java` | 로그인과 내 정보 API 를 받습니다 |
| `service/GoogleTokenVerifier.java` | 구글 공식 라이브러리로 ID 토큰을 검증합니다 |
| `service/AuthService.java` | 회원을 찾아 갱신하거나 새로 등록합니다 |
| `service/TokenIssuer.java` | 로그인 토큰과 OTP 확인 토큰을 발급합니다 |
| `service/Member.java`, `GoogleUser.java` | 회원 정보와 구글 사용자 정보를 담습니다 |
| `mapper/MemberMapper.java` | 회원 테이블을 읽고 씁니다 |

**다른 패키지와의 연결:** 토큰의 서명 키는 `config` 에서 읽습니다. `MemberMapper` 와 `Member` 는 `admin` 과 `config/MemberAccess` 도 함께 씁니다.

로그인 요청은 다음 순서로 지나갑니다.

1. `AuthController` 가 ID 토큰을 받습니다.
2. `GoogleTokenVerifier` 가 토큰을 검증합니다. 구글과 통신할 수 있어 DB 트랜잭션(한 묶음으로 처리하는 DB 작업) 밖에서 끝냅니다.
3. `AuthService` 가 `MemberMapper` 로 회원을 갱신하거나 등록합니다.
4. `TokenIssuer` 가 토큰을 만들고 `AuthController` 가 돌려줍니다.

### admin: 회원 관리와 OTP

관리자가 회원을 승인·거절하고, OTP 를 등록·확인합니다.

| 파일 | 역할 |
|---|---|
| `controller/AdminMemberController.java` | 회원 목록, 승인, 거절 API 를 받습니다 |
| `controller/AdminOtpController.java` | OTP 등록·확인 API 를 받습니다 |
| `service/AdminMemberService.java` | 목록을 조회하고 승인 상태를 바꿉니다 |
| `service/AdminOtpService.java` | 등록, 코드 확인, 실패 횟수와 잠금을 처리합니다 |
| `service/MemberSummary.java` | 회원 목록 한 줄을 담습니다 |
| `otp/Totp.java` | 30초마다 바뀌는 6자리 코드를 계산합니다 |
| `otp/OtpCrypto.java` | OTP 비밀키를 암호화하고 복구 코드를 만듭니다 |
| `otp/OtpRecord.java` | OTP 한 건을 담습니다 |
| `mapper/OtpMapper.java` | OTP 와 복구 코드 테이블을 읽고 씁니다 |

**다른 패키지와의 연결:** 관리자인지는 요청이 들어오기 전에 `config/SecurityConfig` 가 확인합니다. 회원 정보는 `auth` 의 것을 쓰고, 확인에 성공하면 `auth` 의 `TokenIssuer` 로 새 토큰을 받습니다.

OTP 확인 요청은 다음 순서로 지나갑니다.

1. `config` 에서 승인된 관리자인지 확인합니다.
2. `AdminOtpController` 가 코드를 받습니다.
3. `AdminOtpService` 가 `OtpMapper` 로 현재 OTP 를 읽습니다.
4. `OtpCrypto` 로 비밀키를 풀고 `Totp` 로 코드를 비교합니다. 복구 코드라면 해시(되돌릴 수 없게 바꾼 값)를 비교합니다.
5. 성공하면 `TokenIssuer` 가 OTP 확인 토큰을 발급합니다. 실패하면 실패 횟수를 남깁니다.

회원 승인 요청은 `config` 의 권한 확인 → `AdminMemberController` → `AdminMemberService` → `MemberMapper` 순서로 지나갑니다.

### trade: 질문과 사진 전달

승인 회원의 질문과 사진을 AI 서버에 전달하고 결과를 돌려줍니다.

| 파일 | 역할 |
|---|---|
| `controller/TradeController.java` | 질문, 작업 조회, 출처, 사진 API 를 받습니다 |
| `service/TradeJobService.java` | 작업의 주인을 기록하고 확인합니다 |
| `service/TradePhotoService.java` | 사진의 크기·형식·장수를 제한합니다 |
| `service/FastApiClient.java` | AI 서버를 호출하고 오류를 화면 문구로 바꿉니다 |
| `service/TradeJobRequest.java` | 질문 요청 값과 그 검사를 담습니다 |
| `service/TradeJobAccepted.java`, `TradeJobView.java` | 접수 결과와 작업 상태를 담습니다 |

**다른 패키지와의 연결:** 승인 확인은 `config` 가 하고, 실패 응답은 `common` 이 만듭니다. AI 서버의 주소와 내부 토큰은 `config/FastApiProperties` 에서 읽습니다. DB 는 직접 쓰지 않습니다.

질문 요청은 다음 순서로 지나갑니다.

1. `config` 에서 승인 회원인지 확인합니다.
2. `TradeController` 가 요청 값을 검사합니다.
3. `TradeJobService` 가 이어 묻는 질문이면 앞 작업의 주인을 확인합니다.
4. `FastApiClient` 가 내부 토큰을 붙여 AI 서버를 부릅니다.
5. `TradeJobService` 가 작업 번호의 주인을 기록하고, `TradeController` 가 번호를 돌려줍니다.

사진 요청은 `TradeController` → `TradePhotoService` → `FastApiClient` 순서로 지나갑니다.

### board: 게시판

| 파일 | 역할 |
|---|---|
| `controller/BoardController.java` | 게시판 API 를 받습니다 |
| `service/BoardService.java` | 저장 충돌, 삭제·복구 권한, 버전 이력, 댓글 규칙을 처리합니다 |
| `service/Board*.java` | 조회 결과와 요청 값을 담습니다 |
| `mapper/BoardMapper.java` | 게시판 테이블(`TCS_BOARD*`)을 읽고 씁니다 |
| `service/BoardAccess.java` | 게시판 메뉴(`/board/{게시판ID}`)의 조회·생성·수정·삭제 권한을 확인합니다 |
| `controller/BoardAttachController.java` | 첨부 API 를 받고 파일을 중계합니다 |
| `service/BoardAttachService.java`, `BoardAttachUploader.java` | 첨부 한도·권한과 올리는 순서를 처리합니다 |
| `service/BoardStorage.java` | Object Storage 에 파일을 올리고 읽습니다 |
| `service/AttachType.java` | 받는 확장자와 파일 앞부분을 확인합니다 |

### system: 상태 확인

서버가 켜져 있는지 알려 줍니다.

| 파일 | 역할 |
|---|---|
| `controller/HealthController.java` | `GET /api/health` 에 `{"status":"UP"}` 을 돌려줍니다. DB 는 조회하지 않습니다 |
| `mapper/package-info.java`, `service/package-info.java` | 패키지 설명만 있고 코드는 아직 없습니다 |

**다른 패키지와의 연결:** 로그인 없이 부를 수 있게 `config/SecurityConfig` 에 등록되어 있습니다. 이 응답만 `common` 의 공통 응답으로 감싸지 않습니다.

요청은 `config` 의 필터(요청이 컨트롤러에 닿기 전에 거치는 단계)를 지나 `HealthController` 에서 바로 응답합니다.

### config: 보안과 설정

누가 무엇을 부를 수 있는지 정하고, 설정 값을 읽습니다.

| 파일 | 역할 |
|---|---|
| `SecurityConfig.java` | API 별 권한, 토큰 검증, CORS(다른 주소의 화면이 부를 수 있게 허용하는 규칙)를 정합니다 |
| `MemberAccess.java` | 승인·관리자·OTP 확인 여부를 DB 에서 확인합니다 |
| `JwtProperties.java`, `OtpProperties.java`, `AdminProperties.java`, `FastApiProperties.java` | 설정 값을 읽고 올바른지 확인합니다 |
| `FastApiConfig.java` | AI 서버 설정을 등록합니다 |
| `SecretConfigCheck.java` | DB 를 켰는데 필요한 설정이 없으면 시작을 멈춥니다 |
| `StorageConfig.java`, `StorageProperties.java` | 첨부 저장소 주소(`app.storage.par-url`, 비밀값)를 읽습니다 |
| `TransactionAspectConfig.java` | 메서드 이름에 따라 트랜잭션을 겁니다 |
| `MyBatisConfig.java` | DB 조회 결과의 이름 형식을 맞춥니다 |
| `RequestIdFilter.java`, `RequestLoggingConfig.java` | 요청마다 ID 를 붙이고 경로를 로그(서버의 동작 기록)에 남깁니다 |

**다른 패키지와의 연결:** 모든 요청이 컨트롤러에 가기 전에 이 패키지를 지납니다. 권한 확인에는 `auth` 의 `MemberMapper` 와 `admin` 의 `OtpMapper` 를 씁니다.

요청은 다음 순서로 지나갑니다.

1. `RequestIdFilter` 가 요청 ID 를 만듭니다.
2. `SecurityConfig` 의 규칙에 따라 토큰을 검증합니다.
3. 권한이 필요한 API 면 `MemberAccess` 가 DB 에서 확인합니다.
4. 통과하면 해당 컨트롤러로 보내고, 아니면 401(로그인 필요) 또는 403(권한 없음)을 돌려줍니다.

### common: 공통 응답과 오류

모든 API 의 응답 모양을 같게 만듭니다.

| 파일 | 역할 |
|---|---|
| `response/ApiResponse.java` | 공통 응답의 모양입니다 |
| `response/ApiResponseAdvice.java` | 성공 응답을 공통 모양으로 감쌉니다 |
| `exception/ApiException.java` | 일부러 실패를 알릴 때 던지는 예외(오류 객체)입니다 |
| `exception/GlobalExceptionHandler.java` | 예외를 오류 응답으로 바꾸고 내부 원인은 숨깁니다 |
| `util/CamelUtil.java` | 이름 형식을 바꾸는 도구입니다 |

**다른 패키지와의 연결:** `auth`, `admin`, `trade` 가 실패를 알릴 때 `ApiException` 을 씁니다.

요청은 처리가 끝난 뒤 이 패키지를 지납니다. 성공하면 `ApiResponseAdvice` 가 감싸고, 예외가 나면 `GlobalExceptionHandler` 가 오류 응답을 만듭니다.

### resources: 설정 파일과 SQL

Java 코드가 아닌 파일을 둡니다.

| 파일 | 역할 |
|---|---|
| `application.properties` | 공통 설정입니다. 비밀값은 적지 않습니다 |
| `application-db.properties` | DB 를 켤 때 추가로 읽는 설정입니다 |
| `application-secret.properties.sample` | 비밀 설정 파일의 빈 예시입니다 |
| `mappers/auth/MemberMapper.xml`, `mappers/admin/OtpMapper.xml` | `mapper` 가 실행하는 SQL 입니다 |
| `mappers/board/BoardMapper.xml` | 게시판 SQL 입니다 |
| `mappers/board/BoardAttachMapper.xml` | 첨부 SQL 입니다 |
| `logback-spring.xml`, `spy.properties` | 로그 출력 방식입니다 |

**다른 패키지와의 연결:** `config` 가 설정을 읽고, `auth`·`admin` 의 `mapper` 가 XML 의 SQL 을 실행합니다. 서버가 시작할 때 설정을 먼저 읽고, DB 가 필요한 요청에서 SQL 이 실행됩니다.

DB 구조는 팀 ERD 를 참고합니다. 웹 서버 로그 설정은 [nginx 안내](deploy/nginx/README.md)에 있습니다.

DB 스키마는 회원·권한·OTP 같은 공통 데이터를 두는 `TRADE_COMPLIANCE_SYSTEM` 이고, 테이블 접두어는 스키마 이름 앞글자인 `TCS_` 입니다. 새 `TCS_` 테이블의 권한과 별명(Synonym) 규칙은 [AGENTS.md](AGENTS.md) 에 있습니다.

## API

API 는 화면이 이 서버에 요청을 보내는 주소입니다. "누가" 칸은 그 주소를 부를 수 있는 사람입니다.

| API | 누가 | 하는 일 |
|---|---|---|
| `GET /api/health` | 누구나 | 상태 확인 |
| `POST /api/auth/google` | 누구나 | 구글 ID 토큰으로 로그인 |
| `GET /api/auth/me` | 로그인 | 내 정보 |
| `GET /api/menus` | 승인 회원 | 내 권한으로 볼 수 있는 메뉴 |
| `POST /api/trade/jobs` | 승인 회원 | 질문 접수 (202) |
| `GET /api/trade/jobs/{jobId}` | 승인 회원 | 내 작업의 상태와 결과 |
| `GET /api/boards`, `GET /api/boards/{boardId}/pages` | 승인 회원 + 게시판 조회 권한 | 게시판(할 수 있는 일 포함)과 페이지 트리 |
| `POST /api/boards/{boardId}/pages`, `PUT .../pages/{pageId}` | 게시판 생성·수정 권한 | 페이지 만들기·저장. 먼저 고친 사람이 있으면 409 |
| `PUT .../pages/{pageId}/position` | 게시판 수정 권한 | 순서·상위 페이지 바꾸기. 버전 이력은 남기지 않음 |
| `DELETE .../pages/{pageId}/permanent` | 관리자 | 휴지통의 페이지 영구 삭제. 첨부 파일은 저장소에 남고 첨부 행이 정리 목록이 됨 |
| `DELETE .../pages/{pageId}`, `POST .../{pageId}/restore`, `GET .../pages/deleted` | 작성자·관리자 | 삭제(숨김)와 복구. 하위 페이지가 있으면 삭제하지 않음 |
| `GET .../{pageId}/versions[/{versionNo}]` | 승인 회원 | 버전 이력 |
| `GET`·`POST .../{pageId}/comments`, `DELETE .../comments/{commentNo}` | 승인 회원 (삭제는 작성자·관리자) | 댓글 |
| `POST .../{pageId}/views` | 승인 회원 | 조회 수 증가 |
| `GET`·`POST .../{pageId}/attachments`, `GET`·`DELETE .../attachments/{attachNo}` | 승인 회원 (삭제는 올린 사람·관리자) | 첨부 목록·올리기·받기·삭제. 파일당 10MB, 페이지당 30개 |
| `GET /api/trade/sources` | 승인 회원 | 근거 자료의 출처 |
| `POST /api/trade/photos` | 승인 회원 | 사진에서 품명·재질·용도 읽기 |
| `GET /api/admin/otp` | 관리자 | OTP 등록·확인 여부 |
| `POST /api/admin/otp/setup`, `/confirm`, `/verify` | 관리자 | OTP 등록, 등록 확인, 확인 |
| `GET /api/admin/members` | 관리자 + OTP | 회원 목록 |
| `POST /api/admin/members/{mbrId}/approve`, `/reject` | 관리자 + OTP | 승인, 거절 (관리자 계정은 바꿀 수 없습니다) |

응답은 `{"requestId", "status", "data", "error"}` 모양입니다. `/api/health` 만 예외입니다.

## 로컬에서 실행하기

로컬 실행은 내 컴퓨터에서 서버를 띄워 보는 것입니다. JDK 17(Java 개발 도구)이 필요합니다. 아래 명령의 `gradlew` 는 Gradle(Java 프로그램을 빌드하고 실행하는 도구)을 부릅니다.

```bash
./gradlew bootRun
# 확인: http://localhost:8080/api/health
```

- 설정 파일 없이도 서버는 뜹니다. 다만 로그인 API 가 없고 모든 토큰을 거부합니다.
- 이클립스(STS)로 가져왔다면 **Gradle > Refresh Gradle Project** 를 먼저 합니다.

## 비밀 설정 파일

> **주의:** 비밀 설정 파일과 DB 접속 파일은 절대 커밋(변경 내용을 Git 에 기록하는 일)하지 마십시오. 저장소는 누구나 볼 수 있습니다.

로그인까지 실행하려면 비밀값을 담은 파일이 필요합니다. 저장소에 올라가지 않도록 저장소 밖에 둡니다.

1. 사용자 홈 폴더 아래에 `.final-team2` 폴더를 만듭니다.
2. 예시 파일을 그 폴더에 `application-secret.properties` 라는 이름으로 복사합니다.

   ```bash
   mkdir -p ~/.final-team2
   cp src/main/resources/application-secret.properties.sample ~/.final-team2/application-secret.properties
   ```

3. 복사한 파일을 열어 아래 [설정 키](#설정-키)의 값을 채웁니다. 파일은 영문·숫자(ASCII)로 저장하고, 경로를 적을 때는 `/` 를 씁니다.
4. DB 를 쓰려면 `spring.profiles.active=db` 줄의 주석을 풉니다. DB 접속 정보는 팀장에게 받습니다. 테이블이 만들어져 있어야 합니다. DB 구조는 팀 ERD 를 참고합니다.
5. 위 위치에 두었다면 서버가 자동으로 읽습니다. 다른 위치에 두었다면 환경 변수(프로그램 밖에서 넣어 주는 설정 값) `TEAM2_SECRET_FILE` 에 파일 경로를 지정한 뒤 실행합니다.

   ```bash
   export TEAM2_SECRET_FILE=/path/to/secret.properties
   ./gradlew bootRun
   ```

## 설정 키

설정 키는 서버가 실행할 때 읽는 값의 이름입니다. 예시는 모두 **가짜 값**이며, 실제 값은 저장소에 적지 않습니다. DB 접속 정보는 팀장에게 받습니다. DB 를 켰는데 접속 정보가 없으면 서버가 시작되지 않습니다. 표의 Base64 는 컴퓨터의 값을 영문자와 숫자 등의 글자로 적는 방식입니다.

| 이름 | 용도 | 값을 받는 곳 | 가짜 예시 | 없으면 |
|---|---|---|---|---|
| `TEAM2_SECRET_FILE` (환경 변수) | 비밀 설정 파일 위치 | 본인이 정합니다 | `/path/to/secret.properties` | 홈의 기본 위치를 읽습니다 |
| `spring.profiles.active` | DB 사용 여부 | 직접 적습니다 | `db` | DB 없이 뜨고 로그인 API 가 없습니다 |
| `app.security.jwt.secret` | 로그인 토큰 서명 | 로컬은 직접 생성(`openssl rand -base64 48`), 공용 서버는 팀장 | `<32바이트 이상 임의 문자열>` | 모든 토큰을 거부하고 로그인이 실패합니다 |
| `app.security.otp.enc-key` | OTP 비밀키 암호화 | 같은 DB 를 쓰면 팀장에게 받습니다 | `<Base64 32바이트>` | 관리자 기능이 열리지 않습니다 |
| `app.admin.emails` | 관리자 계정 목록 | 팀장에게 확인합니다 | `admin@example.com` | 관리자가 없습니다. 목록에서 빠진 계정은 다음 로그인 때 일반 권한이 됩니다 |
| `app.google.client-id` | 구글 로그인 | 저장소의 `application.properties` 에 이미 있습니다 | `<클라이언트 ID>` | 비워 두면 로그인이 실패합니다 |
| `app.cors.allowed-origins` | 허용할 화면 주소 | 기본값을 씁니다 | `http://localhost:5173` | 기본값(로컬 화면)만 허용합니다 |
| `app.fastapi.base-url` | AI 서버 주소 | 로컬은 기본값, 그 밖은 팀장 | `http://127.0.0.1:8000` | 로컬 AI 서버를 부릅니다 |
| `app.fastapi.internal-token` | AI 서버와 서로 확인하는 값 | 팀장에게 받습니다. 로컬은 직접 만들어 양쪽에 같은 값을 넣습니다 | `<32자 이상 임의 문자열>` | 질문·사진 기능이 동작하지 않습니다 |

OTP 암호화 키를 바꾸거나 잃으면 관리자 OTP 를 다시 등록해야 합니다.

## 테스트

코드를 고친 뒤 기존 동작이 깨지지 않았는지 확인합니다. `src/test/` 에 테스트 코드가 있습니다.

```bash
./gradlew test
```

AI 서버와 DB 없이 실행됩니다. DB 가 필요한 `LoginDbTest` 는 `TEAM2_DB_TEST=true` 이고 DB 접속 정보가 있을 때만 실행합니다.

## 말 풀이

이 문서에 자주 나오는 말을 모았습니다.

| 말 | 뜻 |
|---|---|
| HS 코드(품목번호) | 수입 물건에 붙이는 번호입니다. 한국은 10자리를 씁니다 |
| ID 토큰 | 구글이 "이 사람이 맞다"고 서명해 준 값입니다 |
| JWT | 이 서버가 발급하는 로그인 증표입니다 |
| 승인 회원 | 관리자가 승인한 회원입니다 |
| OTP | 인증 앱이 30초마다 바꿔 보여 주는 6자리 코드입니다 |
| 내부 토큰 | backend 와 fastapi 만 아는 값입니다 |

## 개발 규칙

새 API 는 `SecurityConfig` 에 등록해야 부를 수 있습니다. 빠뜨린 API 가 실수로 공개되지 않게 하기 위해서입니다. 주석은 [주석 가이드](docs/COMMENT_GUIDE.md)를 따릅니다.

## 배포

배포는 만든 프로그램을 운영 서버에 올리는 일입니다. 관리자가 Jenkins(배포 작업을 실행하는 도구)로 수동 배포합니다.
