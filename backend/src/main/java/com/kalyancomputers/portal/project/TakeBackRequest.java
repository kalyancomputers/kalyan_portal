package com.kalyancomputers.portal.project;

import com.kalyancomputers.portal.common.logging.LogText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record TakeBackRequest(
        @NotNull Stage stage,
        @NotBlank(message = "Enter the reason.") @Size(max = 300, message = "The reason is too long.") String reason) {

    TakeBackRequest {
        reason = LogText.clean(reason).strip();
    }
}
