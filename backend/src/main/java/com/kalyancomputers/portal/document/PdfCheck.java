package com.kalyancomputers.portal.document;

import com.kalyancomputers.portal.common.exception.ApiException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;

/** Looks at the content, because a file name proves nothing. This is not a virus scan. */
final class PdfCheck {

    private static final long MAX_BYTES = 25L * 1024 * 1024;
    private static final String START = "%PDF-";
    private static final String END = "%%EOF";
    /** The end mark may be followed by a few other bytes. */
    private static final int END_WITHIN = 1024;

    private PdfCheck() {
    }

    static void check(MultipartFile file) {
        if (file.getSize() > MAX_BYTES) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "FILE_TOO_LARGE", "The PDF is larger than 25 MB.");
        }
        try (InputStream content = file.getInputStream()) {
            String start = text(content.readNBytes(START.length()));
            content.skipNBytes(Math.max(0, file.getSize() - START.length() - END_WITHIN));
            if (!start.equals(START) || !text(content.readAllBytes()).contains(END)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "NOT_A_PDF",
                        "This file is not a PDF, or it is damaged. Choose another file.");
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String text(byte[] bytes) {
        return new String(bytes, StandardCharsets.ISO_8859_1);
    }
}
