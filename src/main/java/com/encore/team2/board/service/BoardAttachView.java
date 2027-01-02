package com.encore.team2.board.service;

import java.time.OffsetDateTime;

/**
 * 화면에 보내는 첨부 한 건.
 *
 * @since 2027. 01. 02
 */
public record BoardAttachView(int attachNo, String fileName, long fileSize, String mimeType, String createUserNm,
        OffsetDateTime createDate, boolean canDelete) {

    static BoardAttachView of(BoardAttach attach, boolean canDelete) {
        return new BoardAttachView(attach.attachNo(), attach.originalFileNm(), attach.fileSize(), attach.mimeType(),
                attach.createUserNm(), attach.createDate(), canDelete);
    }
}
