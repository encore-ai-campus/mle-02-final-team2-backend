package com.encore.team2.board.service;

import java.util.Locale;

/**
 * 첨부로 받는 형식. 확장자와 파일 앞부분이 둘 다 맞아야 한다.
 * svg, html, 실행 파일처럼 브라우저나 PC 에서 실행될 수 있는 것은 목록에 없다.
 *
 * @since 2027. 01. 02
 */
public enum AttachType {
    PNG("image/png", Head.PNG),
    JPG("image/jpeg", Head.JPEG),
    JPEG("image/jpeg", Head.JPEG),
    GIF("image/gif", Head.GIF),
    WEBP("image/webp", Head.WEBP),
    PDF("application/pdf", Head.PDF),
    XLSX("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", Head.ZIP),
    XLS("application/vnd.ms-excel", Head.OLE),
    DOCX("application/vnd.openxmlformats-officedocument.wordprocessingml.document", Head.ZIP),
    DOC("application/msword", Head.OLE),
    PPTX("application/vnd.openxmlformats-officedocument.presentationml.presentation", Head.ZIP),
    PPT("application/vnd.ms-powerpoint", Head.OLE),
    HWP("application/x-hwp", Head.OLE),
    HWPX("application/hwp+zip", Head.ZIP),
    TXT("text/plain", Head.TEXT),
    CSV("text/csv", Head.TEXT),
    ZIP("application/zip", Head.ZIP);

    /** 형식 확인에 읽는 파일 앞부분의 길이 */
    public static final int HEAD_LENGTH = 512;

    private final String mimeType;
    private final Head head;

    AttachType(String mimeType, Head head) {
        this.mimeType = mimeType;
        this.head = head;
    }

    public String mimeType() {
        return mimeType;
    }

    /** 파일 이름의 확장자에 맞는 형식. 받지 않는 확장자면 null */
    public static AttachType fromName(String fileName) {
        String extension = fileName.substring(fileName.lastIndexOf('.') + 1).toUpperCase(Locale.ROOT);
        for (AttachType type : values()) {
            if (fileName.contains(".") && type.name().equals(extension)) {
                return type;
            }
        }
        return null;
    }

    /** 파일 앞부분이 이 형식인지 */
    public boolean matches(byte[] bytes) {
        return switch (head) {
            case PNG -> startsWith(bytes, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A);
            case JPEG -> startsWith(bytes, 0, 0xFF, 0xD8, 0xFF);
            case GIF -> startsWith(bytes, 0, 'G', 'I', 'F', '8');
            case WEBP -> startsWith(bytes, 0, 'R', 'I', 'F', 'F') && startsWith(bytes, 8, 'W', 'E', 'B', 'P');
            case PDF -> startsWith(bytes, 0, '%', 'P', 'D', 'F', '-');
            case ZIP -> startsWith(bytes, 0, 'P', 'K', 3, 4) || startsWith(bytes, 0, 'P', 'K', 5, 6);
            case OLE -> startsWith(bytes, 0, 0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1);
            case TEXT -> text(bytes);
        };
    }

    private static boolean startsWith(byte[] bytes, int offset, int... expected) {
        if (bytes.length < offset + expected.length) {
            return false;
        }
        for (int i = 0; i < expected.length; i++) {
            if ((bytes[offset + i] & 0xFF) != expected[i]) {
                return false;
            }
        }
        return true;
    }

    // 글 파일에는 0 바이트가 없다. UTF-16(엑셀의 '유니코드 텍스트')은 앞의 표시(BOM)로 알아본다.
    private static boolean text(byte[] bytes) {
        if (startsWith(bytes, 0, 0xFF, 0xFE) || startsWith(bytes, 0, 0xFE, 0xFF)) {
            return true;
        }
        for (byte b : bytes) {
            if (b == 0) {
                return false;
            }
        }
        return true;
    }

    private enum Head {
        PNG, JPEG, GIF, WEBP, PDF, ZIP, OLE, TEXT
    }
}
