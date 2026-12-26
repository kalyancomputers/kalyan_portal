package com.kalyancomputers.portal.user;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

record NewPersonRequest(
        @NotNull(message = "Enter a username.")
        @Pattern(regexp = "[A-Za-z0-9._-]{3,50}",
                message = "The username needs 3 to 50 letters, digits, dots, dashes or underscores.")
        String username,
        @NotNull @Valid PersonDetails details) {
}
