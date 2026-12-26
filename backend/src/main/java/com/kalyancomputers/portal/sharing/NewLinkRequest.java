package com.kalyancomputers.portal.sharing;

import com.kalyancomputers.portal.common.logging.LogText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

/** @param validUntil in Indian time */
record NewLinkRequest(
        @NotNull(message = "Select the document.")
        Long documentId,
        @NotBlank(message = "Enter who the link is for.") @Size(max = 200, message = "This text is too long.")
        String note,
        @NotNull(message = "Enter until when the link is valid.")
        LocalDateTime validUntil,
        @NotNull(message = "Select the permission.")
        Boolean mayDownload) {

    NewLinkRequest {
        note = LogText.clean(note).strip();
    }
}
