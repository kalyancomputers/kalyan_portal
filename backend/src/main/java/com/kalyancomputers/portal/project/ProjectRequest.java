package com.kalyancomputers.portal.project;

import com.kalyancomputers.portal.common.logging.LogText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** The date and the engineer are given together, or both left out until the project is allotted. */
record ProjectRequest(
        @NotBlank(message = "Enter the project name.") @Size(max = 200, message = "The project name is too long.")
        String name,
        @NotNull(message = "Select the taluka.")
        Long talukaId,
        LocalDate allottedOn,
        Long engineerId) {

    ProjectRequest {
        name = LogText.clean(name).strip();
    }
}
