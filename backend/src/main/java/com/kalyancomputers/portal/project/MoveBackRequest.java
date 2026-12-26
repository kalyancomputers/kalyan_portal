package com.kalyancomputers.portal.project;

import com.kalyancomputers.portal.common.logging.LogText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** @param stage stays submitted, everything after it is removed. Empty makes the project pending again. */
record MoveBackRequest(
        Stage stage,
        @NotBlank(message = "Enter the reason.") @Size(max = 300, message = "The reason is too long.") String reason) {

    MoveBackRequest {
        reason = LogText.clean(reason).strip();
    }
}
