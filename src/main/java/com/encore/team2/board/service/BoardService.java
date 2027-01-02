package com.encore.team2.board.service;

import com.encore.team2.auth.mapper.MemberMapper;
import com.encore.team2.auth.service.Member;
import com.encore.team2.board.mapper.BoardAttachMapper;
import com.encore.team2.board.mapper.BoardMapper;
import com.encore.team2.common.exception.ApiException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * 위키형 게시판. 읽기·만들기·고치기·삭제는 게시판 메뉴의 권한(BoardAccess)을 따른다.
 * 삭제·복구는 그 권한이 있어도 작성자와 관리자만 한다. 댓글은 읽을 수 있으면 달 수 있다.
 * 저장·삭제·복구마다 버전 번호를 올리고 그때의 제목·본문을 이력에 남긴다. 위치 이동은 이력을 남기지 않는다.
 * 트리 모양을 바꾸는 일(만들기·이동·삭제·복구·영구 삭제)은 게시판 행을 먼저 잠가 한 번에 하나씩 한다.
 *
 * @since 2027. 01. 02
 */
@Service
@Profile("db")
public class BoardService {

    static final int TITLE_MAX_LENGTH = 255;
    // 운영 서버 앞단의 본문 한도(약 1MB) 안에서 한글 본문이 들어가는 길이
    static final int CONTENT_MAX_LENGTH = 200_000;
    static final int COMMENT_MAX_LENGTH = 2_000;

    private static final Logger log = LoggerFactory.getLogger(BoardService.class);

    private final BoardMapper boardMapper;
    private final BoardAttachMapper attachMapper;
    private final MemberMapper memberMapper;
    private final ObjectMapper objectMapper;

    private final BoardAccess access;

    public BoardService(BoardMapper boardMapper, MemberMapper memberMapper, ObjectMapper objectMapper,
            BoardAccess access, BoardAttachMapper attachMapper) {
        this.access = access;
        this.attachMapper = attachMapper;
        this.boardMapper = boardMapper;
        this.memberMapper = memberMapper;
        this.objectMapper = objectMapper;
    }

    /** 회원이 읽을 수 있는 게시판 목록 */
    public List<Board> selectBoards(String mbrId) {
        return access.boards(mbrId);
    }

    /** 삭제하지 않은 페이지 전체. 게시판이 없으면 404 */
    public List<BoardPageNode> selectPageTree(String boardId, String mbrId) {
        access.readable(boardId, mbrId);
        return boardMapper.selectPageNodes(boardId);
    }

    /** 삭제한 페이지 중 요청한 회원이 복구할 수 있는 것. 관리자는 전부 */
    public List<BoardPageNode> selectDeletedPages(String boardId, String mbrId) {
        if (!access.readable(boardId, mbrId).canDelete()) {
            return List.of();
        }
        return boardMapper.selectDeletedPageNodes(boardId, mbrId, admin(mbrId));
    }

    /** 페이지 한 건. 없거나 삭제한 페이지면 404 */
    public BoardPageDetail selectPage(String boardId, String boardPageId, String mbrId) {
        access.readable(boardId, mbrId);
        return detail(boardId, boardPageId, mbrId);
    }

    /** 조회 수를 1 늘린다. 수정 일시·수정자는 바꾸지 않는다. */
    public void updateViewCnt(String boardId, String boardPageId, String mbrId) {
        access.readable(boardId, mbrId);
        boardMapper.updateViewCnt(boardId, boardPageId);
    }

    /** 새 페이지를 만들고 버전 1 을 이력에 남긴다. 상위 페이지가 없거나 삭제됐으면 404 */
    public BoardPageDetail insertPage(String boardId, BoardPageRequest request, String mbrId) {
        access.creatable(boardId, mbrId);
        String title = title(request.title());
        checkContent(request.contentTxt());
        String parentId = request.parentBoardPageId();
        boardMapper.lockBoard(boardId);
        // 상위 페이지를 잠가, 만드는 동안 상위가 삭제되지 않게 한다.
        if (parentId != null) {
            live(boardMapper.lockPage(boardId, parentId));
        }
        String boardPageId = boardMapper.selectNewPageId();
        int sortNo = boardMapper.selectNextSortNo(boardId, parentId);
        boardMapper.insertPage(boardId, boardPageId, parentId, title, request.contentTxt(), sortNo, mbrId);
        boardMapper.insertVersion(boardId, boardPageId, mbrId);
        return detail(boardId, boardPageId, mbrId);
    }

    /** 제목·본문을 저장한다. 읽은 뒤에 다른 사람이 저장했으면 409 VERSION_CONFLICT */
    public BoardPageDetail updatePage(String boardId, String boardPageId, BoardPageRequest request, String mbrId) {
        access.updatable(boardId, mbrId);
        String title = title(request.title());
        checkContent(request.contentTxt());
        if (request.versionNo() == null) {
            throw ApiException.invalid();
        }
        int updated = boardMapper.updatePage(boardId, boardPageId, title, request.contentTxt(), request.versionNo(), mbrId);
        if (updated == 0) {
            // 페이지가 없거나 삭제된 것과 버전이 다른 것을 구분해 알린다.
            live(boardMapper.lockPage(boardId, boardPageId));
            throw versionConflict();
        }
        boardMapper.insertVersion(boardId, boardPageId, mbrId);
        return detail(boardId, boardPageId, mbrId);
    }

    /** 페이지를 숨긴다. 작성자·관리자만 할 수 있고 삭제하지 않은 하위 페이지가 있으면 409 HAS_CHILD */
    public void deletePage(String boardId, String boardPageId, Integer versionNo, String mbrId) {
        access.deletable(boardId, mbrId);
        boardMapper.lockBoard(boardId);
        BoardPageLock page = live(boardMapper.lockPage(boardId, boardPageId));
        requireOwner(page.createUserId(), mbrId);
        if (versionNo == null || versionNo != page.versionNo()) {
            throw versionConflict();
        }
        if (boardMapper.selectLiveChildCnt(boardId, boardPageId) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "HAS_CHILD", "하위 페이지가 있어 삭제할 수 없습니다.");
        }
        boardMapper.updateDelYn(boardId, boardPageId, "Y", mbrId);
        boardMapper.insertVersion(boardId, boardPageId, mbrId);
    }

    /** 삭제한 페이지를 되살린다. 작성자·관리자만 할 수 있고 상위 페이지가 삭제 상태면 409 PARENT_DELETED */
    public BoardPageDetail updateRestore(String boardId, String boardPageId, String mbrId) {
        access.deletable(boardId, mbrId);
        boardMapper.lockBoard(boardId);
        BoardPageLock page = boardMapper.lockPage(boardId, boardPageId);
        if (page == null || !page.deleted()) {
            throw ApiException.notFound();
        }
        requireOwner(page.createUserId(), mbrId);
        if (page.parentBoardPageId() != null) {
            BoardPageLock parent = boardMapper.lockPage(boardId, page.parentBoardPageId());
            if (parent == null || parent.deleted()) {
                throw new ApiException(HttpStatus.CONFLICT, "PARENT_DELETED", "상위 페이지를 먼저 복구하세요.");
            }
        }
        boardMapper.updateDelYn(boardId, boardPageId, "N", mbrId);
        boardMapper.insertVersion(boardId, boardPageId, mbrId);
        return detail(boardId, boardPageId, mbrId);
    }

    /**
     * 페이지를 다른 위치로 옮긴다. 수정 권한이 있어야 한다. 버전 번호와 수정 일시는 바꾸지 않는다.
     * 자기 자신이나 하위 페이지 안이면 409 INVALID_MOVE, 그 사이 목록이 바뀌었으면 409 TREE_CHANGED
     */
    public void updatePagePosition(String boardId, String boardPageId, BoardPageMoveRequest request, String mbrId) {
        access.updatable(boardId, mbrId);
        boardMapper.lockBoard(boardId);
        List<BoardPagePosition> all = boardMapper.selectPagePositions(boardId);
        Map<String, BoardPagePosition> byId = byId(all);
        BoardPagePosition page = byId.get(boardPageId);
        if (page == null || page.deleted()) {
            throw ApiException.notFound();
        }
        String parentId = request.parentBoardPageId();
        if (parentId != null && (byId.get(parentId) == null || byId.get(parentId).deleted())) {
            throw treeChanged();
        }
        // 새 상위에서 최상위까지 거슬러 올라가며 옮기는 페이지가 있는지 본다.
        Set<String> seen = new HashSet<>();
        for (String id = parentId; id != null && seen.add(id);) {
            if (id.equals(boardPageId)) {
                throw new ApiException(HttpStatus.CONFLICT, "INVALID_MOVE", "자기 자신이나 하위 페이지 안으로는 옮길 수 없습니다.");
            }
            BoardPagePosition parent = byId.get(id);
            id = parent == null ? null : parent.parentBoardPageId();
        }
        // 옮겨 갈 층의 페이지(정렬 순)에 끼워 넣고 1부터 다시 번호를 매긴다.
        List<BoardPagePosition> siblings = new ArrayList<>(all.stream()
                .filter(p -> !p.deleted() && Objects.equals(p.parentBoardPageId(), parentId)
                        && !p.boardPageId().equals(boardPageId))
                .toList());
        int index = siblings.size();
        if (request.beforeBoardPageId() != null) {
            index = siblings.stream().map(BoardPagePosition::boardPageId).toList()
                    .indexOf(request.beforeBoardPageId());
            if (index < 0) {
                throw treeChanged();
            }
        }
        siblings.add(index, page);
        for (int i = 0; i < siblings.size(); i++) {
            BoardPagePosition sibling = siblings.get(i);
            if (sibling == page || sibling.sortNo() != i + 1) {
                boardMapper.updatePosition(boardId, sibling.boardPageId(), parentId, i + 1);
            }
        }
    }

    /**
     * 삭제한 페이지와 그 아래 삭제한 페이지를 이력·댓글까지 지운다. 관리자만 할 수 있고 되돌릴 수 없다.
     * 첨부 파일은 서버가 저장소에서 지울 수 없어, 첨부 행을 남겨 정리할 목록으로 쓴다(페이지가 없는 첨부 행).
     */
    public BoardPurgeResult deletePagePermanently(String boardId, String boardPageId, String mbrId) {
        access.readable(boardId, mbrId);
        if (!admin(mbrId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "관리자만 할 수 있습니다.");
        }
        boardMapper.lockBoard(boardId);
        List<BoardPagePosition> all = boardMapper.selectPagePositions(boardId);
        BoardPagePosition page = byId(all).get(boardPageId);
        if (page == null) {
            throw ApiException.notFound();
        }
        if (!page.deleted()) {
            throw new ApiException(HttpStatus.CONFLICT, "NOT_DELETED", "휴지통에 있는 페이지만 영구 삭제할 수 있습니다.");
        }
        Set<String> ids = new HashSet<>(Set.of(boardPageId));
        List<BoardPagePosition> targets = new ArrayList<>(List.of(page));
        for (int i = 0; i < targets.size(); i++) {
            String parentId = targets.get(i).boardPageId();
            for (BoardPagePosition child : all) {
                if (parentId.equals(child.parentBoardPageId()) && ids.add(child.boardPageId())) {
                    targets.add(child);
                }
            }
        }
        if (targets.stream().anyMatch(target -> !target.deleted())) {
            throw new ApiException(HttpStatus.CONFLICT, "HAS_CHILD", "삭제하지 않은 하위 페이지가 있습니다.");
        }
        int attachCount = 0;
        for (BoardPagePosition target : targets) {
            String id = target.boardPageId();
            attachCount += attachMapper.updateAttachRemained(boardId, id, mbrId);
            boardMapper.deleteVersions(boardId, id);
            boardMapper.deleteComments(boardId, id);
            boardMapper.deletePageRow(boardId, id);
        }
        log.info("게시판 페이지 영구 삭제: board={}, page={}, 페이지 {}개, 저장소에 남은 첨부 {}개",
                boardId, boardPageId, targets.size(), attachCount);
        return new BoardPurgeResult(targets.size(), attachCount);
    }

    /** 버전 이력(최신 순). 삭제한 페이지의 이력은 작성자·관리자만 본다. */
    public List<BoardVersionSummary> selectVersions(String boardId, String boardPageId, String mbrId) {
        requireHistory(boardId, boardPageId, mbrId);
        return boardMapper.selectVersions(boardId, boardPageId);
    }

    /** 한 버전의 제목·본문. 없으면 404 */
    public BoardVersion selectVersion(String boardId, String boardPageId, int versionNo, String mbrId) {
        requireHistory(boardId, boardPageId, mbrId);
        BoardVersion version = boardMapper.selectVersion(boardId, boardPageId, versionNo);
        if (version == null) {
            throw ApiException.notFound();
        }
        return version;
    }

    /** 페이지의 댓글(번호 순) */
    public List<BoardCommentView> selectComments(String boardId, String boardPageId, String mbrId) {
        access.readable(boardId, mbrId);
        detail(boardId, boardPageId, mbrId);
        boolean admin = admin(mbrId);
        return boardMapper.selectComments(boardId, boardPageId).stream()
                .map(c -> BoardCommentView.of(c, admin || c.createUserId().equals(mbrId)))
                .toList();
    }

    /** 댓글을 단다. 답글은 한 단계만 된다. */
    public void insertComment(String boardId, String boardPageId, BoardCommentRequest request, String mbrId) {
        access.readable(boardId, mbrId);
        String content = request.contentTxt() == null ? "" : request.contentTxt().strip();
        if (content.isEmpty() || content.length() > COMMENT_MAX_LENGTH) {
            throw ApiException.invalid();
        }
        // 페이지 행을 잠가 같은 페이지의 댓글 번호가 겹치지 않게 한다.
        live(boardMapper.lockPage(boardId, boardPageId));
        Integer parentNo = request.parentCommentNo();
        if (parentNo != null) {
            BoardComment parent = boardMapper.selectComment(boardId, boardPageId, parentNo);
            if (parent == null || parent.deleted() || parent.parentCommentNo() != null) {
                throw ApiException.invalid();
            }
        }
        int commentNo = boardMapper.selectNextCommentNo(boardId, boardPageId);
        boardMapper.insertComment(boardId, boardPageId, commentNo, parentNo, content, mbrId);
    }

    /** 댓글을 숨긴다. 작성자·관리자만 할 수 있다. */
    public void deleteComment(String boardId, String boardPageId, int commentNo, String mbrId) {
        access.readable(boardId, mbrId);
        BoardComment comment = boardMapper.selectComment(boardId, boardPageId, commentNo);
        if (comment == null || comment.deleted()) {
            throw ApiException.notFound();
        }
        requireOwner(comment.createUserId(), mbrId);
        boardMapper.updateCommentDeleted(boardId, boardPageId, commentNo, mbrId);
    }

    private BoardPageDetail detail(String boardId, String boardPageId, String mbrId) {
        BoardPage page = boardMapper.selectPage(boardId, boardPageId);
        if (page == null) {
            throw ApiException.notFound();
        }
        boolean ownerOrAdmin = page.createUserId().equals(mbrId) || admin(mbrId);
        return BoardPageDetail.of(page, ownerOrAdmin && access.readable(boardId, mbrId).canDelete());
    }

    private void requireHistory(String boardId, String boardPageId, String mbrId) {
        access.readable(boardId, mbrId);
        if (boardMapper.selectPage(boardId, boardPageId) != null) {
            return;
        }
        BoardPageLock deleted = boardMapper.selectPageState(boardId, boardPageId);
        if (deleted == null) {
            throw ApiException.notFound();
        }
        requireOwner(deleted.createUserId(), mbrId);
    }

    private static BoardPageLock live(BoardPageLock page) {
        if (page == null || page.deleted()) {
            throw ApiException.notFound();
        }
        return page;
    }

    private static Map<String, BoardPagePosition> byId(List<BoardPagePosition> pages) {
        return pages.stream().collect(Collectors.toMap(BoardPagePosition::boardPageId, Function.identity()));
    }

    private static ApiException treeChanged() {
        return new ApiException(HttpStatus.CONFLICT, "TREE_CHANGED", "다른 사람이 목록을 바꿨습니다. 새 목록에서 다시 옮겨 주세요.");
    }

    private boolean admin(String mbrId) {
        Member member = memberMapper.selectById(mbrId);
        return member != null && member.admin();
    }

    private void requireOwner(String createUserId, String mbrId) {
        if (!createUserId.equals(mbrId) && !admin(mbrId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "작성자와 관리자만 할 수 있습니다.");
        }
    }

    private static ApiException versionConflict() {
        return new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT",
                "다른 사람이 먼저 고쳤습니다. 새로 불러온 뒤 다시 저장하세요.");
    }

    private static String title(String title) {
        String trimmed = title == null ? "" : title.strip();
        if (trimmed.isEmpty() || trimmed.length() > TITLE_MAX_LENGTH) {
            throw ApiException.invalid();
        }
        return trimmed;
    }

    /** 본문은 Tiptap 문서 JSON 이어야 한다. 화면은 이 JSON 을 편집기로만 그리고 HTML 로 넣지 않는다. */
    private void checkContent(String contentTxt) {
        if (contentTxt == null || contentTxt.length() > CONTENT_MAX_LENGTH) {
            throw ApiException.invalid();
        }
        try {
            if (!"doc".equals(objectMapper.readTree(contentTxt).path("type").asString(""))) {
                throw ApiException.invalid();
            }
        } catch (JacksonException e) {
            throw ApiException.invalid();
        }
    }
}
