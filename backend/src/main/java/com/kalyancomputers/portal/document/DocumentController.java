package com.kalyancomputers.portal.document;

import com.kalyancomputers.portal.common.security.CurrentUser;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Engineers view, only the admin uploads. Officers get their own access in step 8b. */
@RestController
@RequestMapping("/api")
@PreAuthorize("hasRole('ADMIN')")
class DocumentController {

    private static final String ADMIN_OR_ENGINEER = "hasAnyRole('ADMIN', 'ENGINEER')";

    private final DocumentService service;

    DocumentController(DocumentService service) {
        this.service = service;
    }

    @GetMapping("/projects/{projectId}/documents")
    @PreAuthorize(ADMIN_OR_ENGINEER)
    List<DocumentResponse> findByProject(@PathVariable Long projectId, @AuthenticationPrincipal CurrentUser user) {
        return service.findByProject(projectId, user);
    }

    @GetMapping("/documents/{id}/pdf")
    @PreAuthorize(ADMIN_OR_ENGINEER)
    ResponseEntity<byte[]> read(@PathVariable Long id, @AuthenticationPrincipal CurrentUser user) {
        DocumentService.Pdf pdf = service.read(id, user);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(pdf.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(pdf.content());
    }

    @PostMapping("/projects/{projectId}/allotment-order")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void addAllotmentOrder(@PathVariable Long projectId, @Valid @ModelAttribute AllotmentOrderRequest request,
            @AuthenticationPrincipal CurrentUser admin) {
        service.addAllotmentOrder(projectId, request, admin);
    }

    @PostMapping("/projects/{projectId}/ts-order")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void submitTsOrder(@PathVariable Long projectId, @Valid @ModelAttribute TsOrderRequest request,
            @AuthenticationPrincipal CurrentUser admin) {
        service.submitTsOrder(projectId, request, admin);
    }
}
