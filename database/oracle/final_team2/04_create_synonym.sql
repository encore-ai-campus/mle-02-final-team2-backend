-- 애플리케이션이 스키마명 없이 접근하기 위한 Private Synonym. 실행 계정: ACADEMY_USER
-- 채번 함수는 시노님을 만들지 않고 FINAL_TEAM2.FN_GET_BIZ_ID 로 호출한다.
CREATE SYNONYM IF NOT EXISTS TEAM2_MBR FOR FINAL_TEAM2.TEAM2_MBR;
