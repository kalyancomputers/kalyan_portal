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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Everyone views what DocumentService allows them. Only the admin uploads and deletes. */
@RestController
@RequestMapping("/api")
@PreAuthorize("hasRole('ADMIN')")
class DocumentController {

    private static final String ADMIN_OR_ENGINEER = "hasAnyRole('ADMIN', 'ENGINEER')";
    private static final String EVERY_ROLE = "hasAnyRole('ADMIN', 'ENGINEER', 'OFFICER')";

    private final DocumentService service;

    DocumentController(DocumentService service) {
        this.service = service;
    }

    @GetMapping("/projects/{projectId}/documents")
    @PreAuthorize(ADMIN_OR_ENGINEER)
    List<DocumentResponse> findByProject(@PathVariable Long projectId, @AuthenticationPrincipal CurrentUser user) {
        return service.findByProject(projectId, user);
    }

    @GetMapping("/documents")
    @PreAuthorize(EVERY_ROLE)
    List<DocumentWithProject> findAll(@AuthenticationPrincipal CurrentUser user) {
        return service.findAll(user);
    }

    @GetMapping("/documents/{id}")
    @PreAuthorize(EVERY_ROLE)
    DocumentWithProject findOne(@PathVariable Long id, @AuthenticationPrincipal CurrentUser user) {
        return service.findOne(id, user);
    }

    @PostMapping("/documents")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void add(@Valid @ModelAttribute NewDocumentRequest request, @AuthenticationPrincipal CurrentUser admin) {
        service.add(request, admin);
    }

    @DeleteMapping("/documents/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable Long id, @AuthenticationPrincipal CurrentUser admin) {
        service.remove(id, admin);
    }

    @GetMapping("/documents/{id}/pdf")
    @PreAuthorize(EVERY_ROLE)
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
    void submitTsOrder(@PathVariable Long projectId, @Valid @ModelAttribute OrderRequest request,
            @AuthenticationPrincipal CurrentUser admin) {
        service.submitOrder(projectId, DocumentKind.TS_ORDER, request, admin);
    }

    @PostMapping("/projects/{projectId}/dtp-order")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void submitDtpOrder(@PathVariable Long projectId, @Valid @ModelAttribute OrderRequest request,
            @AuthenticationPrincipal CurrentUser admin) {
        service.submitOrder(projectId, DocumentKind.DTP_ORDER, request, admin);
    }
}
