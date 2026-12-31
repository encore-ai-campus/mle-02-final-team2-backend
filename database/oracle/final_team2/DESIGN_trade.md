# 상담·평가 테이블 설계 (DDL 작성 전)

테이블 구조와 약어는 승인받았다. 타입·길이·NULL 은 제안이며, DDL 은 따로 확인받은 뒤 만든다.
관리 컬럼 4개(`CREATE_DATE`, `CREATE_USER_ID`, `UPDATE_DATE`, `UPDATE_USER_ID`)는 모든 테이블 끝에 둔다.
물리 FK 와 업무용 CHECK 는 만들지 않는다.

```text
TEAM2_MBR ── TEAM2_CNSL ── TEAM2_CNSL_REQ
TEAM2_EVAL_RUN ── TEAM2_EVAL_RUN_ITEM
```

## TEAM2_CNSL (상담)

| 컬럼 | 설명 | 타입 | PK | NULL |
|---|---|---|---|---|
| `MBR_ID` | 회원 ID | VARCHAR2(20 CHAR) | 1 | N |
| `CNSL_ID` | 상담 ID | VARCHAR2(20 CHAR) | 2 | N |
| `CNSL_TITLE` | 상담 제목 (첫 질문 요약) | VARCHAR2(200 CHAR) | | Y |

## TEAM2_CNSL_REQ (질문·호출 이력)

| 컬럼 | 설명 | 타입 | PK | NULL |
|---|---|---|---|---|
| `MBR_ID` | 회원 ID | VARCHAR2(20 CHAR) | 1 | N |
| `CNSL_ID` | 상담 ID | VARCHAR2(20 CHAR) | 2 | N |
| `REQ_ID` | 요청 ID | VARCHAR2(20 CHAR) | 3 | N |
| `TRACE_ID` | 추적 ID (`X-Request-Id`) | VARCHAR2(36 CHAR) | | Y |
| `ENGN_CD` | 엔진 코드 | VARCHAR2(30 CHAR) | | N |
| `LLM_CD` | LLM 코드 | VARCHAR2(20 CHAR) | | N |
| `MODEL_NM` | 모델 이름 | VARCHAR2(100 CHAR) | | Y |
| `QSTN_BODY` | 질문 원문 | VARCHAR2(4000 CHAR) | | Y |
| `CHC_JSON` | 선택 값 | CLOB | | Y |
| `JOB_STATUS_CD` | 작업 상태 코드 | VARCHAR2(20 CHAR) | | N |
| `ANS_STATUS_CD` | 답변 상태 코드 | VARCHAR2(20 CHAR) | | Y |
| `RESULT_JSON` | 결과 | CLOB | | Y |
| `ERROR_CD` | 오류 코드 | VARCHAR2(50 CHAR) | | Y |
| `ERROR_MSG` | 오류 메시지 | VARCHAR2(1000 CHAR) | | Y |
| `REQ_DATE` | 요청 일시 | TIMESTAMP WITH TIME ZONE | | N |
| `END_DATE` | 종료 일시 | TIMESTAMP WITH TIME ZONE | | Y |
| `LATENCY_MS` | 처리 시간(ms) | NUMBER(10) | | Y |
| `IN_TOKEN_QTY` | 입력 토큰 수 | NUMBER(10) | | Y |
| `OUT_TOKEN_QTY` | 출력 토큰 수 | NUMBER(10) | | Y |

## TEAM2_EVAL_RUN (평가 회차)

| 컬럼 | 설명 | 타입 | PK | NULL |
|---|---|---|---|---|
| `EVAL_RUN_ID` | 평가 회차 ID | VARCHAR2(20 CHAR) | 1 | N |
| `RUN_NM` | 회차 이름 | VARCHAR2(100 CHAR) | | N |
| `QSTN_SET_NM` | 질문 묶음 이름 | VARCHAR2(100 CHAR) | | N |
| `CODE_VER` | 코드 버전 | VARCHAR2(40 CHAR) | | Y |
| `START_DATE` | 시작 일시 | TIMESTAMP WITH TIME ZONE | | N |
| `END_DATE` | 종료 일시 | TIMESTAMP WITH TIME ZONE | | Y |

## TEAM2_EVAL_RUN_ITEM (평가 문항 결과)

| 컬럼 | 설명 | 타입 | PK | NULL |
|---|---|---|---|---|
| `EVAL_RUN_ID` | 평가 회차 ID | VARCHAR2(20 CHAR) | 1 | N |
| `ENGN_CD` | 엔진 코드 | VARCHAR2(30 CHAR) | 2 | N |
| `LLM_CD` | LLM 코드 | VARCHAR2(20 CHAR) | 3 | N |
| `QSTN_ID` | 질문 ID (골든셋의 ID) | VARCHAR2(20 CHAR) | 4 | N |
| `QSTN_BODY` | 질문 원문 | VARCHAR2(4000 CHAR) | | Y |
| `RESP_YN` | 응답 여부 | VARCHAR2(1 CHAR) | | N |
| `ANS_STATUS_CD` | 답변 상태 코드 | VARCHAR2(20 CHAR) | | Y |
| `CRCT_YN` | 정답 여부 | VARCHAR2(1 CHAR) | | Y |
| `LATENCY_MS` | 처리 시간(ms) | NUMBER(10) | | Y |
| `ERROR_CD` | 오류 코드 | VARCHAR2(50 CHAR) | | Y |
| `IN_TOKEN_QTY` | 입력 토큰 수 | NUMBER(10) | | Y |
| `OUT_TOKEN_QTY` | 출력 토큰 수 | NUMBER(10) | | Y |

## 채번과 보관

- `SEQ_TEAM2_CNSL`, `SEQ_TEAM2_CNSL_REQ`, `SEQ_TEAM2_EVAL_RUN` (NOCYCLE). ID 는 `FN_GET_BIZ_ID` 로 받는다.
- 90일이 지난 상담은 `QSTN_BODY`, `CHC_JSON`, `RESULT_JSON`, `CNSL_TITLE` 을 비우고 행과 지표는 남긴다. 평가 테이블은 대상이 아니다.

## 약어

승인받은 약어: CONSULTATION=`CNSL`, EVALUATION=`EVAL`, ENGINE=`ENGN`, QUESTION=`QSTN`, ANSWER=`ANS`, CHOICE=`CHC`, RESPONSE=`RESP`, CORRECT=`CRCT`.
`LLM`, `STATUS` 는 그대로 쓴다.
