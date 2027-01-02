package com.encore.team2.board.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.encore.team2.common.exception.ApiException;
import com.encore.team2.config.StorageProperties;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

/** 첨부 형식 확인, 파일 이름 정리, 저장소 호출을 DB 없이 확인한다. */
class AttachRulesTest {

    @Test
    void extensionAndHeadMustBothMatch() {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        byte[] html = "<html>".getBytes(StandardCharsets.UTF_8);
        assertTrue(AttachType.fromName("그림.PNG").matches(png));
        assertFalse(AttachType.fromName("a.png").matches(html));
        assertFalse(AttachType.fromName("a.pdf").matches(png));
        assertTrue(AttachType.fromName("a.csv").matches("가,나".getBytes(StandardCharsets.UTF_8)));
        assertFalse(AttachType.fromName("a.txt").matches(new byte[] {'M', 'Z', 0, 0}));
        assertNull(AttachType.fromName("a.svg"));
        assertNull(AttachType.fromName("a.html"));
        assertNull(AttachType.fromName("a.exe"));
        assertNull(AttachType.fromName("pdf"));
    }

    @Test
    void fileNameLosesPathAndControlCharacters() {
        assertEquals("b.pdf", BoardAttachUploader.cleanName("..\\a/b.pdf"));
        assertEquals("ab.txt", BoardAttachUploader.cleanName("a\r\nb.txt"));
        assertThrows(ApiException.class, () -> BoardAttachUploader.cleanName("a/"));
    }

    @Test
    void storageSendsLengthAndHidesAddressOnFailure() throws IOException {
        AtomicReference<String> length = new AtomicReference<>();
        AtomicReference<byte[]> saved = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/secret-token/o/", exchange -> {
            if (exchange.getRequestMethod().equals("PUT")) {
                length.set(exchange.getRequestHeaders().getFirst("Content-Length"));
                saved.set(exchange.getRequestBody().readAllBytes());
                exchange.sendResponseHeaders(200, -1);
            } else {
                exchange.sendResponseHeaders(500, -1);
            }
            exchange.close();
        });
        server.start();
        try {
            BoardStorage storage = new BoardStorage(new StorageProperties(
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/secret-token/o"));
            storage.put("board/1/2/x", new ByteArrayInputStream(new byte[] {1, 2, 3}), 3);
            assertEquals("3", length.get());
            assertArrayEquals(new byte[] {1, 2, 3}, saved.get());
            ApiException error = assertThrows(ApiException.class, () -> storage.get("board/1/2/x"));
            assertFalse(error.getMessage().contains("secret-token"));
            assertNull(error.getCause());
        } finally {
            server.stop(0);
        }
        assertThrows(ApiException.class, () -> new BoardStorage(new StorageProperties("")).requireEnabled());
    }
}
