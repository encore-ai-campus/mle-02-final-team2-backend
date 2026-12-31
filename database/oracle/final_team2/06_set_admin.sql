-- 이미 가입한 계정을 관리자·승인으로 지정한다. 05 다음에 실행한다.
-- 이메일은 실행할 때 입력한다. 파일에 적지 않는다.
-- 권한의 기준은 app.admin.emails 설정이다. 설정에 없는 계정은 다음 로그인 때 일반 권한으로 돌아간다.
-- 평소에는 app.admin.emails 설정에 넣고 로그인하면 되므로, 로그인 전에 지정해야 할 때만 쓴다.
UPDATE FINAL_TEAM2.TEAM2_MBR
   SET ROLE_CD = 'ADMIN',
       APRV_STATUS_CD = 'APPROVED',
       APRV_USER_ID = MBR_ID,
       APRV_DATE = SYSTIMESTAMP,
       UPDATE_DATE = SYSTIMESTAMP,
       UPDATE_USER_ID = MBR_ID
 WHERE LOWER(EML) = LOWER('&ADMIN_EMAIL');

COMMIT;
