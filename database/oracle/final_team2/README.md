# FINAL_TEAM2 Oracle 스키마

이 폴더에는 backend 가 쓰는 테이블을 만드는 SQL 이 있습니다. 스키마(schema)는 DB 에서 테이블 같은 객체를 묶어 두는 공간입니다.

파일 이름 앞의 번호 순서대로 실행합니다. `01`, `05`, `09` ~ `11` 은 ADMIN 계정이, `02` ~ `04`, `06` ~ `08` 은 ACADEMY_USER 계정이, `12` 는 TRADE_COMPLIANCE_ASSISTANT 계정이 실행합니다. DB 접속 정보는 팀장에게 받습니다. 비밀 값은 이 폴더에 적지 않고, DB 접속 파일은 커밋하지 않습니다.

| 파일 | 하는 일 |
|---|---|
| `01_create_schema_admin.sql` | 스키마를 만들고 권한을 줍니다 |
| `02_create_tables.sql` | 회원 테이블과 시퀀스(번호를 차례로 내주는 객체)를 만듭니다 |
| `03_create_id_function.sql` | 업무 ID 를 만드는 함수를 만듭니다 |
| `04_create_synonym.sql` | 스키마 이름 없이 부를 수 있는 별명(Synonym)을 만듭니다 |
| `05_alter_member_approval.sql` | 회원 승인 상태와 권한 컬럼을 추가합니다 |
| `06_set_admin.sql` | 이미 가입한 계정을 관리자로 지정합니다 (필요할 때만) |
| `07_create_member_otp.sql` | 관리자 OTP 테이블을 만듭니다 |
| `08_reset_member_otp.sql` | 관리자 OTP 를 초기화합니다 (필요할 때만) |
| `09_grant_trade_compliance_assistant.sql` | TRADE_COMPLIANCE_ASSISTANT 계정에 회원 테이블·시퀀스·ID 함수 권한을 줍니다 |
| `10_create_synonym_trade_compliance_assistant.sql` | 그 계정에서 스키마 이름 없이 부를 별명을 만듭니다 |
| `11_revoke_trade_compliance_assistant.sql` | `09`, `10` 을 되돌립니다 (필요할 때만) |
| `12_check_trade_compliance_assistant.sql` | `09`, `10` 이 적용됐는지 조회로 확인합니다 |

`FINAL_TEAM2` 에 새 테이블이나 시퀀스를 만들면 TRADE_COMPLIANCE_ASSISTANT 의 권한(`09`)과 별명(`10`), 되돌리기(`11`)도 함께 추가합니다.

## TEAM2_MBR (회원 정보)

로그인한 사람과 승인 상태를 저장합니다.

- 한 행은 구글 계정 하나의 회원입니다. PK(행을 구별하는 기본 키) `MBR_ID` 는 대리키(업무 의미 없이 새로 만든 번호)이며, 이후 자식 테이블이 이어받습니다.
- `GOOGLE_SUB_ID` 는 구글 ID 토큰의 `sub`(구글이 계정마다 주는 고정 값)입니다. 회원을 찾는 기준이며 UNIQUE(중복 불가)입니다. 이메일은 바뀔 수 있어 식별에 쓰지 않습니다.
- 물리 FK(DB 가 강제하는 테이블 사이 참조 규칙)는 없습니다. `MBR_ID` 를 이어받는 OTP 테이블도 FK 없이 연결합니다.
- `APRV_STATUS_CD` 는 `PENDING`, `APPROVED`, `REJECTED` 중 하나이고, `ROLE_CD` 는 `ADMIN`, `USER` 중 하나입니다. `APRV_USER_ID` 는 처리한 관리자의 `MBR_ID` 입니다. 업무용 CHECK(DB 의 값 검사 규칙)는 두지 않고 애플리케이션이 검증합니다.
- `05` 를 실행하기 전에는 회원 승인 기능이 들어간 애플리케이션이 로그인에 실패합니다. 그래서 DDL(테이블을 만들거나 바꾸는 SQL)을 먼저 실행하고 배포합니다.
- `06` 은 로그인 전에 관리자를 지정해야 할 때만 씁니다. 평소에는 `app.admin.emails` 설정으로 충분합니다.

## 업무 ID

업무 ID 는 `YYYYMMDD_NNNNNN` 모양(날짜와 번호)의 식별 값입니다.

- `FN_GET_BIZ_ID('<테이블>')` 를 INSERT(행 추가) 전에 직접 호출합니다. 컬럼 기본값(DEFAULT)으로 번호를 만들지 않습니다.
- 원래 설계 표준인 `CYCLE MAXVALUE 999999` 대신 `NOCYCLE MAXVALUE 99999999999` 를 씁니다. CYCLE(끝 번호 뒤에 처음으로 돌아감)은 같은 날 999,999 건을 넘기면 같은 ID 가 다시 나오기 때문입니다. 100만 미만의 ID 형식은 원래 표준과 같습니다.
- 시퀀스를 다시 만들거나 데이터를 옮길 때는 다음 값이 기존 최대 번호보다 커야 합니다. 그렇지 않으면 ID 가 겹칩니다.

## 약어

컬럼 이름은 단어를 줄여 씁니다. 같은 단어를 사람마다 다르게 줄이지 않기 위해 아래처럼 정합니다.

표준 용어 사전에 있는 것은 `ID`(identifier), `NM`(name)입니다.

아래는 사전에 없어 새로 제안하는 것이며, 사전 등록 대상입니다.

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

`STATUS`, `ROLE`, `LLM` 은 그대로 씁니다.

`GOOGLE`, `LAST`, `AT` 은 줄이지 않습니다. 관리 컬럼 4개(`CREATE_DATE`, `CREATE_USER_ID`, `UPDATE_DATE`, `UPDATE_USER_ID`)는 원래 설계 표준의 고정 이름을 씁니다.

## TEAM2_MBR_OTP, TEAM2_MBR_OTP_RCVR (관리자 OTP)

관리자의 OTP(인증 앱의 일회용 코드) 정보와 복구 코드를 저장합니다.

- `TEAM2_MBR_OTP` 의 PK 는 `(MBR_ID, OTP_NO)` 입니다. `OTP_NO` 는 `SEQ_TEAM2_MBR_OTP` 로 부여합니다. `OTP_STATUS_CD` 는 `PENDING`, `ACTIVE`, `REVOKED` 중 하나입니다.
- `TEAM2_MBR_OTP_RCVR` 의 PK 는 `(MBR_ID, OTP_NO, RCVR_NO)` 입니다. 복구 코드가 유출되지 않게 해시(되돌릴 수 없게 바꾼 값)만 저장합니다.
- `RCVR_NO` 는 `SEQ_TEAM2_MBR_OTP_RCVR` 로 부여합니다. 두 시퀀스는 `MAXVALUE 999999 CYCLE` 입니다. 물리 FK 와 CHECK 는 없습니다. 행은 지우지 않습니다.
- `07` 을 ACADEMY_USER 로 실행해 만들고, 초기화는 `08` 로 합니다. DDL 을 먼저 실행하고 `app.security.otp.enc-key` 를 설정한 뒤 배포합니다.
- 새 약어는 `RECOVERY=RCVR`, `SECRET=SCRT`, `ENCRYPT=ENC`, `CONFIRM=CNFM`, `COUNT=CNT` 입니다.
