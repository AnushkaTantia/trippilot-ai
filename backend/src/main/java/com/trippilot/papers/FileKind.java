package com.trippilot.papers;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

/** The kinds of files that we keep. What is in the file counts, not what the browser says about it. */
enum FileKind {

    PDF("application/pdf", "pdf"), JPEG("image/jpeg", "jpg"), PNG("image/png", "png"), WEBP("image/webp", "webp");

    private final String contentType;
    private final String ending;

    FileKind(String contentType, String ending) {
        this.contentType = contentType;
        this.ending = ending;
    }

    static Optional<FileKind> of(byte[] content) {
        return Arrays.stream(values()).filter(kind -> kind.matches(content)).findFirst();
    }

    private boolean matches(byte[] content) {
        return switch (this) {
            case PDF -> has(content, 0, "%PDF-");
            case JPEG -> has(content, 0, "\u00ff\u00d8\u00ff");
            case PNG -> has(content, 0, "\u0089PNG\r\n\u001a\n");
            case WEBP -> has(content, 0, "RIFF") && has(content, 8, "WEBP");
        };
    }

    private static boolean has(byte[] content, int from, String mark) {
        byte[] bytes = mark.getBytes(StandardCharsets.ISO_8859_1);
        return content.length >= from + bytes.length
                && Arrays.equals(content, from, from + bytes.length, bytes, 0, bytes.length);
    }

    String contentType() {
        return contentType;
    }

    String ending() {
        return ending;
    }
}
