package com.encore.team2.board.service;

import com.encore.team2.board.mapper.BoardMapper;
import com.encore.team2.common.exception.ApiException;
import java.util.List;
import java.util.function.Predicate;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * 게시판 권한. 게시판의 메뉴(MENU_URL = /board/{게시판ID})에 준 역할별 조회·생성·수정·삭제 여부를 따른다.
 * 연결한 메뉴가 없거나 조회 권한이 없으면 게시판이 없는 것처럼 404 로 답한다.
 *
 * @since 2027. 01. 02
 */
@Component
@Profile("db")
public class BoardAccess {

    private final BoardMapper boardMapper;

    public BoardAccess(BoardMapper boardMapper) {
        this.boardMapper = boardMapper;
    }

    /** 회원이 읽을 수 있는 게시판(메뉴 순서) */
    List<Board> boards(String mbrId) {
        return boardMapper.selectBoards(mbrId);
    }

    Board readable(String boardId, String mbrId) {
        Board board = boardMapper.selectBoard(boardId, mbrId);
        if (board == null) {
            throw ApiException.notFound();
        }
        return board;
    }

    Board creatable(String boardId, String mbrId) {
        return require(boardId, mbrId, Board::canCreate);
    }

    Board updatable(String boardId, String mbrId) {
        return require(boardId, mbrId, Board::canUpdate);
    }

    Board deletable(String boardId, String mbrId) {
        return require(boardId, mbrId, Board::canDelete);
    }

    private Board require(String boardId, String mbrId, Predicate<Board> allowed) {
        Board board = readable(boardId, mbrId);
        if (!allowed.test(board)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "이 게시판에서는 할 수 없는 작업입니다.");
        }
        return board;
    }
}
