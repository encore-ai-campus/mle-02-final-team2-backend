-- 회원 승인 상태와 권한 컬럼 추가. 실행 계정: ADMIN (ACADEMY_USER 에는 ALTER 권한이 없다). 다시 실행해도 안전하다.
-- 기존 행은 기본값(PENDING, USER)이 된다. 관리자는 app.admin.emails 설정 또는 06 스크립트로 지정한다.
-- 이 DB 는 ALTER TABLE ADD 에 IF NOT EXISTS 를 쓸 수 없어 컬럼이 없을 때만 실행한다.
DECLARE
    v_count NUMBER;
BEGIN
    SELECT COUNT(*) INTO v_count FROM all_tab_columns
     WHERE owner = 'FINAL_TEAM2' AND table_name = 'TEAM2_MBR' AND column_name = 'APRV_STATUS_CD';
    IF v_count = 0 THEN
        EXECUTE IMMEDIATE q'[
            ALTER TABLE FINAL_TEAM2.TEAM2_MBR ADD (
                APRV_STATUS_CD VARCHAR2(20 CHAR) DEFAULT 'PENDING' NOT NULL,
                ROLE_CD        VARCHAR2(20 CHAR) DEFAULT 'USER' NOT NULL,
                APRV_USER_ID   VARCHAR2(50 CHAR),
                APRV_DATE      TIMESTAMP WITH TIME ZONE
            )]';
    END IF;
END;
/

COMMENT ON COLUMN FINAL_TEAM2.TEAM2_MBR.APRV_STATUS_CD IS '승인 상태 코드 (PENDING, APPROVED, REJECTED)';
COMMENT ON COLUMN FINAL_TEAM2.TEAM2_MBR.ROLE_CD        IS '권한 코드 (ADMIN, USER)';
COMMENT ON COLUMN FINAL_TEAM2.TEAM2_MBR.APRV_USER_ID   IS '승인·거절 처리자 ID';
COMMENT ON COLUMN FINAL_TEAM2.TEAM2_MBR.APRV_DATE      IS '승인·거절 처리 일시';
