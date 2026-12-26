package com.kalyancomputers.portal.document;

import com.kalyancomputers.portal.common.logging.LogText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;

/** A TS order or a DTP order. */
record OrderRequest(
        @NotBlank(message = "Enter the order number.") @Size(max = 100, message = "The order number is too long.")
        String number,
        @NotNull(message = "Enter the order date.") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate date,
        @NotBlank(message = "Enter the document name.") @Size(max = 200, message = "The document name is too long.")
        String name,
        @NotNull(message = "Choose the PDF of the order.")
        MultipartFile file) {

    OrderRequest {
        number = LogText.clean(number).strip();
        name = LogText.clean(name).strip();
    }
}
