package com.encore.team2.board.mapper;

import com.encore.team2.board.service.Board;
import com.encore.team2.board.service.BoardComment;
import com.encore.team2.board.service.BoardPage;
import com.encore.team2.board.service.BoardPageLock;
import com.encore.team2.board.service.BoardPageNode;
import com.encore.team2.board.service.BoardPagePosition;
import com.encore.team2.board.service.BoardVersion;
import com.encore.team2.board.service.BoardVersionSummary;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 게시판(TCS_BOARD*) Mapper. SQL 은 resources/mappers/board/BoardMapper.xml 에 있다.
 *
 * @since 2027. 01. 02
 */
@Mapper
public interface BoardMapper {

    /** 회원에게 조회 권한이 있는 게시판(메뉴 순서) */
    List<Board> selectBoards(@Param("mbrId") String mbrId);

    /** 사용 중이고 회원에게 조회 권한이 있는 게시판. 없으면 null */
    Board selectBoard(@Param("boardId") String boardId, @Param("mbrId") String mbrId);

    List<BoardPageNode> selectPageNodes(@Param("boardId") String boardId);

    /** 게시판 행을 트랜잭션이 끝날 때까지 잠근다. 트리 모양을 바꾸기 전에 부른다. */
    String lockBoard(@Param("boardId") String boardId);

    /** 삭제한 것까지 모든 페이지의 위치(정렬 순) */
    List<BoardPagePosition> selectPagePositions(@Param("boardId") String boardId);

    /** 상위 페이지와 정렬 번호만 바꾼다. */
    int updatePosition(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId,
            @Param("parentBoardPageId") String parentBoardPageId, @Param("sortNo") int sortNo);

    int deleteVersions(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId);

    int deleteComments(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId);

    /** 삭제한(DEL_YN='Y') 페이지 행을 지운다. */
    int deletePageRow(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId);

    /** 삭제한 페이지. admin 이 아니면 mbrId 가 만든 것만 */
    List<BoardPageNode> selectDeletedPageNodes(@Param("boardId") String boardId, @Param("mbrId") String mbrId,
            @Param("admin") boolean admin);

    /** 삭제하지 않은 페이지. 없으면 null */
    BoardPage selectPage(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId);

    /** 페이지 행을 트랜잭션이 끝날 때까지 잠그고 읽는다. 삭제한 페이지도 읽는다. */
    BoardPageLock lockPage(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId);

    /** 잠그지 않고 읽는다. 삭제한 페이지도 읽는다. */
    BoardPageLock selectPageState(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId);

    int selectLiveChildCnt(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId);

    String selectNewPageId();

    int selectNextSortNo(@Param("boardId") String boardId, @Param("parentBoardPageId") String parentBoardPageId);

    int insertPage(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId,
            @Param("parentBoardPageId") String parentBoardPageId, @Param("title") String title,
            @Param("contentTxt") String contentTxt, @Param("sortNo") int sortNo, @Param("mbrId") String mbrId);

    /** 버전이 versionNo 인 삭제 전 페이지만 고친다. 고친 행 수 */
    int updatePage(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId,
            @Param("title") String title, @Param("contentTxt") String contentTxt,
            @Param("versionNo") int versionNo, @Param("mbrId") String mbrId);

    int updateDelYn(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId,
            @Param("delYn") String delYn, @Param("mbrId") String mbrId);

    int updateViewCnt(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId);

    /** 페이지의 지금 제목·본문·버전 번호를 이력에 복사한다. */
    int insertVersion(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId,
            @Param("mbrId") String mbrId);

    List<BoardVersionSummary> selectVersions(@Param("boardId") String boardId,
            @Param("boardPageId") String boardPageId);

    BoardVersion selectVersion(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId,
            @Param("versionNo") int versionNo);

    List<BoardComment> selectComments(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId);

    BoardComment selectComment(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId,
            @Param("commentNo") int commentNo);

    int selectNextCommentNo(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId);

    int insertComment(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId,
            @Param("commentNo") int commentNo, @Param("parentCommentNo") Integer parentCommentNo,
            @Param("contentTxt") String contentTxt, @Param("mbrId") String mbrId);

    int updateCommentDeleted(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId,
            @Param("commentNo") int commentNo, @Param("mbrId") String mbrId);
}
