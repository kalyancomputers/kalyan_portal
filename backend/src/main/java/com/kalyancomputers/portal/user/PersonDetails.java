package com.kalyancomputers.portal.user;

import com.kalyancomputers.portal.common.logging.LogText;
import com.kalyancomputers.portal.location.AreaRef;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/** What the admin can change about an engineer or officer. Areas are only used for officers. */
record PersonDetails(
        @NotBlank(message = "Enter the full name.") @Size(max = 150, message = "The name is too long.")
        String fullName,
        @Size(max = 100, message = "The designation is too long.")
        String designation,
        @Email(message = "Enter a valid email address.") @Size(max = 254, message = "The email address is too long.")
        String email,
        @Pattern(regexp = "\\+?[0-9][0-9 ]{8,14}[0-9]", message = "Enter a valid mobile number.")
        String phone,
        @Size(max = 500, message = "Too many areas.")
        List<@NotNull @Valid AreaRef> areas) {

    PersonDetails {
        fullName = LogText.clean(fullName).strip();
        designation = emptyToNull(designation);
        email = emptyToNull(email);
        phone = emptyToNull(phone);
        areas = areas == null ? List.of() : areas;
    }

    private static String emptyToNull(String text) {
        String clean = LogText.clean(text).strip();
        return clean.isEmpty() ? null : clean;
    }
}
