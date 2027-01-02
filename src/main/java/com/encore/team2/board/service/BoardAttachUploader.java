package com.encore.team2.board.service;

import com.encore.team2.common.exception.ApiException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * 업로드 순서: 이름·크기·형식 확인 → DB 확인 → 저장소에 올리기(트랜잭션 밖) → DB 기록.
 *
 * @since 2027. 01. 02
 */
@Component
@Profile("db")
public class BoardAttachUploader {

    static final int FILE_NAME_MAX_LENGTH = 255;

    private final BoardAttachService service;
    private final BoardStorage storage;

    public BoardAttachUploader(BoardAttachService service, BoardStorage storage) {
        this.service = service;
        this.storage = storage;
    }

    /**
     * @param fileName 화면이 보낸 원본 이름
     * @param length   본문 길이(Content-Length). 모르면 -1
     */
    public BoardAttachView upload(String boardId, String boardPageId, String fileName, long length, InputStream body,
            String mbrId) throws IOException {
        storage.requireEnabled();
        String name = cleanName(fileName);
        AttachType type = AttachType.fromName(name);
        if (type == null) {
            throw unsupported();
        }
        if (length <= 0) {
            throw ApiException.invalid();
        }
        if (length > BoardAttachService.MAX_FILE_SIZE) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "FILE_TOO_LARGE", "파일은 10MB 까지 올릴 수 있습니다.");
        }
        byte[] head = body.readNBytes((int) Math.min(AttachType.HEAD_LENGTH, length));
        if (!type.matches(head)) {
            throw unsupported();
        }
        service.selectUploadCheck(boardId, boardPageId, length, mbrId);
        // 저장 키에는 원본 이름을 넣지 않는다.
        String key = "board/" + boardId + "/" + boardPageId + "/" + UUID.randomUUID();
        storage.put(key, new SequenceInputStream(new ByteArrayInputStream(head), body), length);
        return service.insertAttach(boardId, boardPageId, name, key, length, type.mimeType(), mbrId);
    }

    // 경로 부분과 제어 문자를 뺀다.
    static String cleanName(String fileName) {
        String name = fileName.substring(Math.max(fileName.lastIndexOf('/'), fileName.lastIndexOf('\\')) + 1)
                .replaceAll("\\p{Cntrl}", "")
                .strip();
        if (name.isEmpty() || name.length() > FILE_NAME_MAX_LENGTH) {
            throw ApiException.invalid();
        }
        return name;
    }

    private static ApiException unsupported() {
        return new ApiException(HttpStatus.BAD_REQUEST, "UNSUPPORTED_FILE",
                "올릴 수 없는 파일입니다. 확장자와 실제 형식을 확인하세요.");
    }
}
