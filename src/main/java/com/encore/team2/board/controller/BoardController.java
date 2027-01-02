package com.encore.team2.board.controller;

import com.encore.team2.board.service.Board;
import com.encore.team2.board.service.BoardCommentRequest;
import com.encore.team2.board.service.BoardCommentView;
import com.encore.team2.board.service.BoardPageDetail;
import com.encore.team2.board.service.BoardPageMoveRequest;
import com.encore.team2.board.service.BoardPageNode;
import com.encore.team2.board.service.BoardPageRequest;
import com.encore.team2.board.service.BoardPurgeResult;
import com.encore.team2.board.service.BoardService;
import com.encore.team2.board.service.BoardVersion;
import com.encore.team2.board.service.BoardVersionSummary;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 게시판 API. 승인된 회원인지는 SecurityConfig 에서 확인하고, 작성자·관리자 확인은 서비스가 한다.
 *
 * @since 2027. 01. 02
 */
@RestController
@Profile("db")
@RequestMapping("/api/boards")
public class BoardController {

    private final BoardService service;

    public BoardController(BoardService service) {
        this.service = service;
    }

    /** GET /api/boards — 내가 읽을 수 있는 게시판과 할 수 있는 일 */
    @GetMapping
    public List<Board> boards(@AuthenticationPrincipal Jwt jwt) {
        return service.selectBoards(jwt.getSubject());
    }

    /** GET /api/boards/{boardId}/pages — 페이지 트리 */
    @GetMapping("/{boardId}/pages")
    public List<BoardPageNode> tree(@PathVariable("boardId") String boardId, @AuthenticationPrincipal Jwt jwt) {
        return service.selectPageTree(boardId, jwt.getSubject());
    }

    /** GET /api/boards/{boardId}/pages/deleted — 내가 복구할 수 있는 삭제한 페이지 */
    @GetMapping("/{boardId}/pages/deleted")
    public List<BoardPageNode> deleted(@PathVariable("boardId") String boardId, @AuthenticationPrincipal Jwt jwt) {
        return service.selectDeletedPages(boardId, jwt.getSubject());
    }

    /** GET /api/boards/{boardId}/pages/{boardPageId} — 페이지 읽기 */
    @GetMapping("/{boardId}/pages/{boardPageId}")
    public BoardPageDetail page(@PathVariable("boardId") String boardId,
            @PathVariable("boardPageId") String boardPageId, @AuthenticationPrincipal Jwt jwt) {
        return service.selectPage(boardId, boardPageId, jwt.getSubject());
    }

    /** POST .../{boardPageId}/views — 조회 수 1 증가. 저장 뒤 다시 읽을 때는 세지 않도록 읽기와 나눴다. */
    @PostMapping("/{boardId}/pages/{boardPageId}/views")
    public void view(@PathVariable("boardId") String boardId, @PathVariable("boardPageId") String boardPageId,
            @AuthenticationPrincipal Jwt jwt) {
        service.updateViewCnt(boardId, boardPageId, jwt.getSubject());
    }

    /** POST /api/boards/{boardId}/pages — 페이지 만들기 */
    @PostMapping("/{boardId}/pages")
    public BoardPageDetail create(@PathVariable("boardId") String boardId, @RequestBody BoardPageRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return service.insertPage(boardId, request, jwt.getSubject());
    }

    /** PUT /api/boards/{boardId}/pages/{boardPageId} — 저장 */
    @PutMapping("/{boardId}/pages/{boardPageId}")
    public BoardPageDetail update(@PathVariable("boardId") String boardId,
            @PathVariable("boardPageId") String boardPageId, @RequestBody BoardPageRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return service.updatePage(boardId, boardPageId, request, jwt.getSubject());
    }

    /** DELETE /api/boards/{boardId}/pages/{boardPageId}?versionNo= — 삭제 (작성자·관리자) */
    @DeleteMapping("/{boardId}/pages/{boardPageId}")
    public void delete(@PathVariable("boardId") String boardId, @PathVariable("boardPageId") String boardPageId,
            @RequestParam("versionNo") Integer versionNo, @AuthenticationPrincipal Jwt jwt) {
        service.deletePage(boardId, boardPageId, versionNo, jwt.getSubject());
    }

    /** POST .../{boardPageId}/restore — 복구 (작성자·관리자) */
    @PostMapping("/{boardId}/pages/{boardPageId}/restore")
    public BoardPageDetail restore(@PathVariable("boardId") String boardId,
            @PathVariable("boardPageId") String boardPageId, @AuthenticationPrincipal Jwt jwt) {
        return service.updateRestore(boardId, boardPageId, jwt.getSubject());
    }

    /** PUT .../{boardPageId}/position — 순서·상위 페이지 바꾸기 */
    @PutMapping("/{boardId}/pages/{boardPageId}/position")
    public void move(@PathVariable("boardId") String boardId, @PathVariable("boardPageId") String boardPageId,
            @RequestBody BoardPageMoveRequest request, @AuthenticationPrincipal Jwt jwt) {
        service.updatePagePosition(boardId, boardPageId, request, jwt.getSubject());
    }

    /** DELETE .../{boardPageId}/permanent — 휴지통의 페이지 영구 삭제 (관리자) */
    @DeleteMapping("/{boardId}/pages/{boardPageId}/permanent")
    public BoardPurgeResult purge(@PathVariable("boardId") String boardId,
            @PathVariable("boardPageId") String boardPageId, @AuthenticationPrincipal Jwt jwt) {
        return service.deletePagePermanently(boardId, boardPageId, jwt.getSubject());
    }

    /** GET .../{boardPageId}/versions — 버전 이력 */
    @GetMapping("/{boardId}/pages/{boardPageId}/versions")
    public List<BoardVersionSummary> versions(@PathVariable("boardId") String boardId,
            @PathVariable("boardPageId") String boardPageId, @AuthenticationPrincipal Jwt jwt) {
        return service.selectVersions(boardId, boardPageId, jwt.getSubject());
    }

    /** GET .../{boardPageId}/versions/{versionNo} — 한 버전의 제목·본문 */
    @GetMapping("/{boardId}/pages/{boardPageId}/versions/{versionNo}")
    public BoardVersion version(@PathVariable("boardId") String boardId,
            @PathVariable("boardPageId") String boardPageId, @PathVariable("versionNo") int versionNo,
            @AuthenticationPrincipal Jwt jwt) {
        return service.selectVersion(boardId, boardPageId, versionNo, jwt.getSubject());
    }

    /** GET .../{boardPageId}/comments — 댓글 목록 */
    @GetMapping("/{boardId}/pages/{boardPageId}/comments")
    public List<BoardCommentView> comments(@PathVariable("boardId") String boardId,
            @PathVariable("boardPageId") String boardPageId, @AuthenticationPrincipal Jwt jwt) {
        return service.selectComments(boardId, boardPageId, jwt.getSubject());
    }

    /** POST .../{boardPageId}/comments — 댓글 달기 */
    @PostMapping("/{boardId}/pages/{boardPageId}/comments")
    public void comment(@PathVariable("boardId") String boardId, @PathVariable("boardPageId") String boardPageId,
            @RequestBody BoardCommentRequest request, @AuthenticationPrincipal Jwt jwt) {
        service.insertComment(boardId, boardPageId, request, jwt.getSubject());
    }

    /** DELETE .../{boardPageId}/comments/{commentNo} — 댓글 삭제 (작성자·관리자) */
    @DeleteMapping("/{boardId}/pages/{boardPageId}/comments/{commentNo}")
    public void deleteComment(@PathVariable("boardId") String boardId,
            @PathVariable("boardPageId") String boardPageId, @PathVariable("commentNo") int commentNo,
            @AuthenticationPrincipal Jwt jwt) {
        service.deleteComment(boardId, boardPageId, commentNo, jwt.getSubject());
    }
}
