# FINAL_TEAM2 Oracle 스키마

`01` 과 `05` 는 ADMIN, `02` ~ `04` 와 `06` 은 ACADEMY_USER 가 번호 순서로 실행한다. 비밀 값은 이 폴더에 적지 않는다.

## TEAM2_MBR (회원 정보)

- 한 행: 구글 계정 하나의 회원. PK `MBR_ID` 는 대리키이며 이후 자식 테이블이 승계한다.
- `GOOGLE_SUB_ID` 는 구글 ID 토큰의 `sub`. 회원을 찾는 기준이며 UNIQUE 다. 이메일은 바뀔 수 있어 식별에 쓰지 않는다.
- 물리 FK 는 없다. 현재 자식 테이블도 없다.
- `APRV_STATUS_CD`: `PENDING`, `APPROVED`, `REJECTED`. `ROLE_CD`: `ADMIN`, `USER`. `APRV_USER_ID` 는 처리한 관리자의 `MBR_ID` 다. 업무용 CHECK 는 두지 않고 애플리케이션이 검증한다.
- `05` 를 실행하기 전에는 회원 승인 기능이 들어간 애플리케이션이 로그인에 실패한다. DDL 을 먼저 실행하고 배포한다.
- `06` 은 로그인 전에 관리자를 지정해야 할 때만 쓴다. 평소에는 `app.admin.emails` 로 충분하다.

## 업무 ID

- `FN_GET_BIZ_ID('<테이블>')` 를 INSERT 전에 명시 호출한다 (DEFAULT 채번 금지).
- 아카이브 설계 가이드의 `CYCLE MAXVALUE 999999` 대신 `NOCYCLE MAXVALUE 99999999999` 를 쓴다.
  CYCLE 은 같은 날 999,999 건을 넘기면 같은 ID 가 다시 나온다. 100만 미만의 ID 형식은 가이드와 같다.
- 시퀀스를 다시 만들거나 데이터를 옮길 때는 다음 값이 기존 최대 번호보다 커야 한다.

## 약어

표준 용어 사전에 있는 것: `ID`(identifier), `NM`(name)

사전에 없어 새로 제안하는 것 (사전 등록 대상):

| 용어 | 약어 |
|---|---|
| MEMBER | MBR |
| LOGIN | LGN |
| EMAIL | EML |
| SUBJECT | SUB |
| APPROVAL | APRV |
| CONSULTATION | CNSL |
| EVALUATION | EVAL |
| ENGINE | ENGN |
| QUESTION | QSTN |
| ANSWER | ANS |
| CHOICE | CHC |
| RESPONSE | RESP |
| CORRECT | CRCT |

`STATUS`, `ROLE`, `LLM` 은 그대로 쓴다.

`GOOGLE`, `LAST`, `AT` 은 줄이지 않는다. 관리 컬럼 4개는 설계 가이드의 고정 이름을 쓴다.

## TEAM2_MBR_OTP, TEAM2_MBR_OTP_RCVR (관리자 OTP)

- `TEAM2_MBR_OTP`: PK `(MBR_ID, OTP_NO)`. `OTP_NO` 는 `SEQ_TEAM2_MBR_OTP` 로 부여한다. `OTP_STATUS_CD`: `PENDING`, `ACTIVE`, `REVOKED`.
- `TEAM2_MBR_OTP_RCVR`: PK `(MBR_ID, OTP_NO, RCVR_NO)`. 복구 코드는 해시만 저장한다.
- `RCVR_NO` 는 `SEQ_TEAM2_MBR_OTP_RCVR` 로 부여한다. 두 시퀀스는 `MAXVALUE 999999 CYCLE` 이다. 물리 FK 와 CHECK 는 없다. 행은 지우지 않는다.
- 실행: `07` (ACADEMY_USER). 초기화: `08`. DDL 을 먼저 실행하고 `app.security.otp.enc-key` 를 설정한 뒤 배포한다.
- 새 약어: `RECOVERY=RCVR`, `SECRET=SCRT`, `ENCRYPT=ENC`, `CONFIRM=CNFM`, `COUNT=CNT`.
