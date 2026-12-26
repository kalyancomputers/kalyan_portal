package com.kalyancomputers.portal.document;

import com.kalyancomputers.portal.common.logging.LogText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.multipart.MultipartFile;

/** A document from the Documents screen. */
record NewDocumentRequest(
        @NotNull(message = "Select the project.")
        Long projectId,
        @NotNull(message = "Select the category.")
        DocumentKind kind,
        @NotBlank(message = "Enter the document name.") @Size(max = 200, message = "The document name is too long.")
        String name,
        @NotNull(message = "Choose the PDF.")
        MultipartFile file) {

    NewDocumentRequest {
        name = LogText.clean(name).strip();
    }
}
