package com.kalyancomputers.portal.location;

import com.kalyancomputers.portal.common.logging.LogText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record AreaRequest(
        @NotBlank(message = "Enter a name.") @Size(max = 100, message = "Use at most 100 characters.")
        String name) {

    AreaRequest {
        name = LogText.clean(name).strip();
    }
}
