package com.kalyancomputers.portal.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record ChangePasswordRequest(
        @NotBlank(message = "Enter your current password.") @Size(max = 200, message = "The password is too long.")
        String currentPassword,
        @NotBlank(message = "Enter a new password.")
        @Size(min = PasswordRules.MIN_LENGTH, max = PasswordRules.MAX_BYTES, message = PasswordRules.MESSAGE)
        String newPassword) {

    @Override
    public String toString() {
        return "ChangePasswordRequest[hidden]";
    }
}
