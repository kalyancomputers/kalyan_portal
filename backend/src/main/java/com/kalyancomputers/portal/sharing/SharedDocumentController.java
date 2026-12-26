package com.kalyancomputers.portal.sharing;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Works without a login (SecurityConfig): whoever has the secret of a valid link sees its document. */
@RestController
class SharedDocumentController {

    private final LinkService service;

    SharedDocumentController(LinkService service) {
        this.service = service;
    }

    @PostMapping("/api/shared-document")
    SharedDocumentResponse describe(@Valid @RequestBody OpenLinkRequest request) {
        return service.describe(request.token());
    }

    @PostMapping("/api/shared-document/pdf")
    ResponseEntity<byte[]> read(@Valid @RequestBody OpenLinkRequest request) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).body(service.read(request.token()));
    }
}
