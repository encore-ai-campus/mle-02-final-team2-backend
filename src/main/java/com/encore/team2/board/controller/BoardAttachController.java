package com.encore.team2.board.controller;

import com.encore.team2.board.service.BoardAttach;
import com.encore.team2.board.service.BoardAttachService;
import com.encore.team2.board.service.BoardAttachUploader;
import com.encore.team2.board.service.BoardAttachView;
import com.encore.team2.board.service.BoardStorage;
import com.encore.team2.common.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 게시판 첨부 API. 저장소 주소와 저장 키는 응답에 넣지 않고 backend 가 파일을 중계한다.
 *
 * @since 2027. 01. 02
 */
@RestController
@Profile("db")
@RequestMapping("/api/boards/{boardId}/pages/{boardPageId}/attachments")
public class BoardAttachController {

    private final BoardAttachService service;
    private final BoardAttachUploader uploader;
    private final BoardStorage storage;

    public BoardAttachController(BoardAttachService service, BoardAttachUploader uploader, BoardStorage storage) {
        this.service = service;
        this.uploader = uploader;
        this.storage = storage;
    }

    /** GET .../attachments — 첨부 목록 */
    @GetMapping
    public List<BoardAttachView> list(@PathVariable("boardId") String boardId,
            @PathVariable("boardPageId") String boardPageId, @AuthenticationPrincipal Jwt jwt) {
        return service.selectAttaches(boardId, boardPageId, jwt.getSubject());
    }

    /**
     * POST .../attachments — 올리기. 본문이 파일 바이트이고 이름은 X-File-Name 헤더(URL 인코딩)로 받는다.
     * 주소에 넣으면 접속 로그에 남고, multipart 는 임시 파일을 만든다.
     */
    @PostMapping
    public BoardAttachView upload(@PathVariable("boardId") String boardId,
            @PathVariable("boardPageId") String boardPageId, @RequestHeader("X-File-Name") String encodedName,
            HttpServletRequest request, @AuthenticationPrincipal Jwt jwt) throws IOException {
        String fileName;
        try {
            fileName = URLDecoder.decode(encodedName, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw ApiException.invalid();
        }
        return uploader.upload(boardId, boardPageId, fileName, request.getContentLengthLong(),
                request.getInputStream(), jwt.getSubject());
    }

    /** GET .../attachments/{attachNo} — 내려받기. 그림도 attachment 로 보내 브라우저가 바로 열지 않게 한다. */
    @GetMapping("/{attachNo}")
    public void download(@PathVariable("boardId") String boardId, @PathVariable("boardPageId") String boardPageId,
            @PathVariable("attachNo") int attachNo, @AuthenticationPrincipal Jwt jwt, HttpServletResponse response)
            throws IOException {
        BoardAttach attach = service.selectDownload(boardId, boardPageId, attachNo, jwt.getSubject());
        // 저장소에서 못 읽으면 헤더를 쓰기 전에 오류 응답이 나가게 먼저 연다.
        try (InputStream body = storage.get(attach.storageKey())) {
            response.setContentType(attach.mimeType());
            response.setContentLengthLong(attach.fileSize());
            response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                    .filename(attach.originalFileNm(), StandardCharsets.UTF_8).build().toString());
            response.setHeader("X-Content-Type-Options", "nosniff");
            body.transferTo(response.getOutputStream());
        }
    }

    /** DELETE .../attachments/{attachNo} — 삭제 (올린 사람·관리자) */
    @DeleteMapping("/{attachNo}")
    public void delete(@PathVariable("boardId") String boardId, @PathVariable("boardPageId") String boardPageId,
            @PathVariable("attachNo") int attachNo, @AuthenticationPrincipal Jwt jwt) {
        service.deleteAttach(boardId, boardPageId, attachNo, jwt.getSubject());
    }
}
