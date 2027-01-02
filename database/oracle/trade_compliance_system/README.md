# TRADE_COMPLIANCE_SYSTEM Oracle 스키마

회원·권한·OTP·게시판처럼 시스템이 공통으로 쓰는 데이터를 두는 스키마입니다. 스키마(schema)는 DB 에서 테이블 같은 객체를 묶어 두는 공간입니다. 이 스키마는 객체를 소유만 하며 접속하지 않습니다.

테이블 접두어는 스키마 이름 단어의 앞글자입니다.

| 스키마 | 접두어 |
|---|---|
| `TRADE_COMPLIANCE_ASSISTANT` | `TCA_` |
| `TRADE_COMPLIANCE_SYSTEM` | `TCS_` |

파일 이름 앞의 번호 순서대로 ADMIN 계정이 실행합니다. 사용자 생성, 권한, 별명(Synonym) 스크립트는 이 저장소에 두지 않습니다. 비밀 값은 이 폴더에 적지 않습니다.

| 파일 | 하는 일 |
|---|---|
| `01_create_tables.sql` | 회원·OTP 테이블, 시퀀스(번호를 차례로 내주는 객체), 코멘트를 만듭니다 |
| `02_create_id_function.sql` | 업무 ID 를 만드는 함수를 만듭니다 |
| `03_create_menu_role_tables.sql` | 메뉴·권한 테이블, 인덱스, 코멘트를 만듭니다 |

> **새 `TCS_` 테이블이나 시퀀스를 만들면 접속 계정 권한과 별명도 함께 줘야 합니다.**

## TCS_MBR (회원 정보)

로그인한 사람과 승인 상태를 저장합니다.

- 한 행은 구글 계정 하나의 회원입니다. PK(행을 구별하는 기본 키) `MBR_ID` 는 대리키(업무 의미 없이 새로 만든 번호)이며, 이후 자식 테이블이 이어받습니다.
- `GOOGLE_SUB_ID` 는 구글 ID 토큰의 `sub`(구글이 계정마다 주는 고정 값)입니다. 회원을 찾는 기준이며 UNIQUE(중복 불가)입니다. 이메일은 바뀔 수 있어 식별에 쓰지 않습니다.
- 물리 FK(DB 가 강제하는 테이블 사이 참조 규칙)는 없습니다. `MBR_ID` 를 이어받는 OTP 테이블도 FK 없이 연결합니다.
- `APRV_STATUS_CD` 는 `PENDING`, `APPROVED`, `REJECTED` 중 하나이고, `ROLE_CD` 는 `ADMIN`, `USER` 중 하나입니다. `APRV_USER_ID` 는 처리한 관리자의 `MBR_ID` 입니다. 업무용 CHECK(DB 의 값 검사 규칙)는 두지 않고 애플리케이션이 검증합니다.
- 관리자는 `app.admin.emails` 설정으로 지정합니다.

## TCS_MBR_OTP, TCS_MBR_OTP_RCVR (관리자 OTP)

관리자의 OTP(인증 앱의 일회용 코드) 정보와 복구 코드를 저장합니다.

- `TCS_MBR_OTP` 의 PK 는 `(MBR_ID, OTP_NO)` 입니다. `OTP_NO` 는 `SEQ_TCS_MBR_OTP` 로 부여합니다. `OTP_STATUS_CD` 는 `PENDING`, `ACTIVE`, `REVOKED` 중 하나입니다.
- `TCS_MBR_OTP_RCVR` 의 PK 는 `(MBR_ID, OTP_NO, RCVR_NO)` 입니다. 복구 코드가 유출되지 않게 해시(되돌릴 수 없게 바꾼 값)만 저장합니다.
- `RCVR_NO` 는 `SEQ_TCS_MBR_OTP_RCVR` 로 부여합니다. 행은 지우지 않습니다.

## 메뉴·권한

| 테이블 | 한 행 | PK |
|---|---|---|
| `TCS_ROLE` | 권한 하나 (`ROLE_ADMIN`, `ROLE_USER`) | `ROLE_ID` |
| `TCS_MENU` | 메뉴 하나. 대메뉴는 `PARENT_MENU_ID` 가 없습니다 | `MENU_ID` |
| `TCS_REL_ROLE_MENU` | 권한별 메뉴 허용 (조회·등록·수정·삭제) | `ROLE_ID, MENU_ID` |
| `TCS_REL_MBR_ROLE` | 회원별 권한 | `MBR_ID, ROLE_ID` |

- `ROLE_ID`, `MENU_ID` 는 사람이 정하는 코드라 시퀀스를 쓰지 않습니다.
- 참/거짓은 `*_YN` 컬럼에 `Y`/`N` 으로 두고 CHECK 로 값을 막습니다. 업무용 CHECK 를 두지 않는 규칙의 승인된 예외입니다.
- 행은 지우지 않고 `USE_YN = 'N'` 으로 회수합니다.
- 지금은 회원의 `ROLE_CD` 와 `TCS_REL_MBR_ROLE` 을 함께 기록하고, 권한 판정은 `ROLE_CD` 로 합니다.

## 업무 ID

업무 ID 는 `YYYYMMDD_NNNNNN` 모양(날짜와 번호)의 식별 값입니다.

- `TRADE_COMPLIANCE_SYSTEM.FN_GET_BIZ_ID('<테이블>')` 를 INSERT(행 추가) 전에 직접 호출합니다. 컬럼 기본값(DEFAULT)으로 번호를 만들지 않습니다.
- 시퀀스는 `MINVALUE 1 MAXVALUE 999999 CYCLE NOCACHE NOORDER` 입니다. CYCLE 은 끝 번호 뒤에 처음으로 돌아가는 설정입니다. 날짜가 앞에 붙으므로 다른 날짜의 ID 와는 겹치지 않습니다. 같은 날 한 시퀀스에서 999,999 건을 넘게 발급하는 설계는 따로 정합니다.
- 시퀀스를 다시 만들거나 데이터를 옮길 때는 다음 값이 기존 최대 번호보다 커야 합니다.

## 약어

컬럼 이름은 단어를 줄여 씁니다. 전체 목록은 [AGENTS.md](../../../AGENTS.md#약어)에 있습니다. OTP 테이블의 약어는 `RECOVERY=RCVR`, `SECRET=SCRT`, `ENCRYPT=ENC`, `CONFIRM=CNFM`, `COUNT=CNT` 입니다.
