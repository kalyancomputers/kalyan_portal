package com.kalyancomputers.portal.sharing;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The secret comes in the body and never in the address, because addresses are logged. */
record OpenLinkRequest(
        @NotBlank(message = "This link is not complete.") @Size(max = 100, message = "This link is not valid.")
        String token) {

    @Override
    public String toString() {
        return "OpenLinkRequest[hidden]";
    }
}
