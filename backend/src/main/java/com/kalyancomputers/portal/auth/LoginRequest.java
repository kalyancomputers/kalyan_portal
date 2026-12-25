package com.kalyancomputers.portal.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record LoginRequest(
        @NotBlank(message = "Enter your username.") @Size(max = 50, message = "The username is too long.")
        String username,
        @NotBlank(message = "Enter your password.") @Size(max = 200, message = "The password is too long.")
        String password) {

    /** Spring logs request objects at debug level. People also type passwords into the username field. */
    @Override
    public String toString() {
        return "LoginRequest[hidden]";
    }
}
