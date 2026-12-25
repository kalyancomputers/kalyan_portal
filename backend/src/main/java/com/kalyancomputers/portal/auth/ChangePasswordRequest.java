package com.kalyancomputers.portal.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record ChangePasswordRequest(
        @NotBlank(message = "Enter your current password.") @Size(max = 200, message = "The password is too long.")
        String currentPassword,
        @NotBlank(message = "Enter a new password.")
        @Size(min = 10, max = 72, message = "Use between 10 and 72 characters.")
        String newPassword) {

    @Override
    public String toString() {
        return "ChangePasswordRequest[hidden]";
    }
}
