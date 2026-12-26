package com.kalyancomputers.portal.project;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

record SubmitStageRequest(@NotNull Stage stage, @NotNull(message = "Enter the date.") LocalDate doneOn) {
}
