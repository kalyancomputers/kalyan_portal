package com.kalyancomputers.portal.document;

import com.kalyancomputers.portal.common.logging.LogText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;

record TsOrderRequest(
        @NotBlank(message = "Enter the TS order number.")
        @Size(max = 100, message = "The TS order number is too long.")
        String number,
        @NotNull(message = "Enter the TS order date.") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate date,
        @NotNull(message = "Choose the PDF of the TS order.")
        MultipartFile file) {

    TsOrderRequest {
        number = LogText.clean(number).strip();
    }
}
