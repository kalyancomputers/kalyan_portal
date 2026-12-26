package com.kalyancomputers.portal.project;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

record ExpectedDays(
        @NotNull Stage stage,
        @NotNull(message = "Enter the days.")
        @Min(value = 1, message = "Enter 1 to 999 days.") @Max(value = 999, message = "Enter 1 to 999 days.")
        Integer days) {
}
