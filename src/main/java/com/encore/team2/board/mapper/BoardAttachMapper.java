package com.encore.team2.board.mapper;

import com.encore.team2.board.service.BoardAttach;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 게시판 첨부(TCS_BOARD_PAGE_ATTACH) Mapper. SQL 은 resources/mappers/board/BoardAttachMapper.xml 에 있다.
 *
 * @since 2027. 01. 02
 */
@Mapper
public interface BoardAttachMapper {

    List<BoardAttach> selectAttaches(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId);

    /** 삭제하지 않은 첨부. 없으면 null */
    BoardAttach selectAttach(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId,
            @Param("attachNo") int attachNo);

    int selectAttachCnt(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId);

    /** 삭제한 것까지 더한 전체 바이트 */
    long selectTotalSize();

    int selectNextAttachNo(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId);

    int insertAttach(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId,
            @Param("attachNo") int attachNo, @Param("originalFileNm") String originalFileNm,
            @Param("storageKey") String storageKey, @Param("fileSize") long fileSize,
            @Param("mimeType") String mimeType, @Param("mbrId") String mbrId);

    /** 페이지를 영구 삭제할 때 그 첨부를 모두 숨긴다. 행은 저장소에 남은 파일의 기록이 된다. 행 수 */
    int updateAttachRemained(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId,
            @Param("mbrId") String mbrId);

    int updateAttachDeleted(@Param("boardId") String boardId, @Param("boardPageId") String boardPageId,
            @Param("attachNo") int attachNo, @Param("mbrId") String mbrId);
}
