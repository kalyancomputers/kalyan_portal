package com.kalyancomputers.portal.project;

import com.kalyancomputers.portal.common.logging.LogText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

record CorrectDateRequest(
        @NotNull Stage stage,
        @NotNull(message = "Enter the correct date.") LocalDate doneOn,
        @NotBlank(message = "Enter the reason.") @Size(max = 300, message = "The reason is too long.") String reason) {

    CorrectDateRequest {
        reason = LogText.clean(reason).strip();
    }
}
