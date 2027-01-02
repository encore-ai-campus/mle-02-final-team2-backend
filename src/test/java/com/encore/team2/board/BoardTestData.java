package com.encore.team2.board;

import org.springframework.jdbc.core.JdbcTemplate;

/** DB 테스트용 게시판과 메뉴 권한. 테스트 트랜잭션 안에서 만들고 롤백한다. */
final class BoardTestData {

    private BoardTestData() {
    }

    /**
     * 메뉴가 연결된 게시판을 만든다. 관리자는 전부 할 수 있다.
     *
     * @param userWrite false 면 일반 회원은 조회만 한다 (공지사항과 같은 권한)
     * @return 게시판 ID
     */
    static String board(JdbcTemplate jdbc, boolean userWrite) {
        String suffix = userWrite ? "RW" : "RO";
        String boardId = "TEST_" + suffix;
        String menuId = "TEST_BOARD_" + suffix;
        jdbc.update("INSERT INTO TCS_BOARD (BOARD_ID, BOARD_NM, CREATE_USER_ID, UPDATE_USER_ID) "
                + "VALUES (?, ?, 'test', 'test')", boardId, "시험 " + suffix);
        jdbc.update("INSERT INTO TCS_MENU (MENU_ID, MENU_NM, MENU_URL, SORT_NO, USE_YN, CREATE_USER_ID, UPDATE_USER_ID) "
                + "VALUES (?, '시험', ?, 99, 'N', 'test', 'test')", menuId, "/board/" + boardId);
        grant(jdbc, "ROLE_ADMIN", menuId, "Y");
        grant(jdbc, "ROLE_USER", menuId, userWrite ? "Y" : "N");
        return boardId;
    }

    private static void grant(JdbcTemplate jdbc, String roleId, String menuId, String write) {
        jdbc.update("INSERT INTO TCS_REL_ROLE_MENU (ROLE_ID, MENU_ID, READ_YN, CRT_YN, UPD_YN, DEL_YN, "
                + "CREATE_USER_ID, UPDATE_USER_ID) VALUES (?, ?, 'Y', ?, ?, ?, 'test', 'test')",
                roleId, menuId, write, write, write);
    }
}
