package com.encore.team2.board.service;

import com.encore.team2.auth.mapper.MemberMapper;
import com.encore.team2.auth.service.Member;
import com.encore.team2.board.mapper.BoardAttachMapper;
import com.encore.team2.board.mapper.BoardMapper;
import com.encore.team2.common.exception.ApiException;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * 첨부의 DB 쪽 규칙: 개수·용량 한도, 볼 수 있는 사람, 삭제할 수 있는 사람.
 *
 * @since 2027. 01. 02
 */
@Service
@Profile("db")
public class BoardAttachService {

    static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    static final int MAX_PER_PAGE = 30;
    // 삭제한 첨부의 파일도 저장소에 남으므로 전체 용량에는 포함한다.
    static final long MAX_TOTAL_SIZE = 5L * 1024 * 1024 * 1024;

    private final BoardMapper boardMapper;
    private final BoardAttachMapper attachMapper;
    private final MemberMapper memberMapper;

    private final BoardAccess access;

    public BoardAttachService(BoardMapper boardMapper, BoardAttachMapper attachMapper, MemberMapper memberMapper,
            BoardAccess access) {
        this.access = access;
        this.boardMapper = boardMapper;
        this.attachMapper = attachMapper;
        this.memberMapper = memberMapper;
    }

    /** 삭제하지 않은 페이지의 첨부 목록 */
    public List<BoardAttachView> selectAttaches(String boardId, String boardPageId, String mbrId) {
        boolean canDelete = requireReadable(boardId, boardPageId, mbrId).canDelete();
        boolean admin = admin(mbrId);
        return attachMapper.selectAttaches(boardId, boardPageId).stream()
                .map(a -> BoardAttachView.of(a, canDelete && (admin || a.createUserId().equals(mbrId))))
                .toList();
    }

    /** 내려받을 첨부. 삭제한 페이지의 첨부는 페이지 작성자와 관리자만 받는다. */
    public BoardAttach selectDownload(String boardId, String boardPageId, int attachNo, String mbrId) {
        requireReadable(boardId, boardPageId, mbrId);
        return requireAttach(boardId, boardPageId, attachNo);
    }

    /** 올리기 전 확인. 저장소에 보낸 뒤 버려지는 파일을 줄인다. */
    public void selectUploadCheck(String boardId, String boardPageId, long fileSize, String mbrId) {
        access.creatable(boardId, mbrId);
        if (boardMapper.selectPage(boardId, boardPageId) == null) {
            throw ApiException.notFound();
        }
        requireRoom(boardId, boardPageId, fileSize);
    }

    /** 저장소에 올린 파일을 기록한다. 페이지 행을 잠가 첨부 번호와 개수가 어긋나지 않게 한다. */
    public BoardAttachView insertAttach(String boardId, String boardPageId, String fileName, String storageKey,
            long fileSize, String mimeType, String mbrId) {
        Board board = access.creatable(boardId, mbrId);
        BoardPageLock page = boardMapper.lockPage(boardId, boardPageId);
        if (page == null || page.deleted()) {
            throw ApiException.notFound();
        }
        requireRoom(boardId, boardPageId, fileSize);
        int attachNo = attachMapper.selectNextAttachNo(boardId, boardPageId);
        attachMapper.insertAttach(boardId, boardPageId, attachNo, fileName, storageKey, fileSize, mimeType, mbrId);
        return BoardAttachView.of(attachMapper.selectAttach(boardId, boardPageId, attachNo), board.canDelete());
    }

    /** 첨부를 숨긴다. 게시판의 삭제 권한이 있는 올린 사람과 관리자만 할 수 있다. 저장소의 파일은 남는다. */
    public void deleteAttach(String boardId, String boardPageId, int attachNo, String mbrId) {
        access.deletable(boardId, mbrId);
        requireReadable(boardId, boardPageId, mbrId);
        BoardAttach attach = requireAttach(boardId, boardPageId, attachNo);
        if (!attach.createUserId().equals(mbrId) && !admin(mbrId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "올린 사람과 관리자만 삭제할 수 있습니다.");
        }
        attachMapper.updateAttachDeleted(boardId, boardPageId, attachNo, mbrId);
    }

    private BoardAttach requireAttach(String boardId, String boardPageId, int attachNo) {
        BoardAttach attach = attachMapper.selectAttach(boardId, boardPageId, attachNo);
        if (attach == null) {
            throw ApiException.notFound();
        }
        return attach;
    }

    private void requireRoom(String boardId, String boardPageId, long fileSize) {
        if (attachMapper.selectAttachCnt(boardId, boardPageId) >= MAX_PER_PAGE) {
            throw new ApiException(HttpStatus.CONFLICT, "ATTACH_LIMIT", "한 페이지에는 첨부를 30개까지 둘 수 있습니다.");
        }
        if (attachMapper.selectTotalSize() + fileSize > MAX_TOTAL_SIZE) {
            throw new ApiException(HttpStatus.CONFLICT, "STORAGE_FULL", "첨부 저장 공간이 가득 찼습니다. 관리자에게 알려 주세요.");
        }
    }

    private Board requireReadable(String boardId, String boardPageId, String mbrId) {
        Board board = access.readable(boardId, mbrId);
        BoardPageLock page = boardMapper.selectPageState(boardId, boardPageId);
        if (page == null || (page.deleted() && !page.createUserId().equals(mbrId) && !admin(mbrId))) {
            throw ApiException.notFound();
        }
        return board;
    }

    private boolean admin(String mbrId) {
        Member member = memberMapper.selectById(mbrId);
        return member != null && member.admin();
    }
}
