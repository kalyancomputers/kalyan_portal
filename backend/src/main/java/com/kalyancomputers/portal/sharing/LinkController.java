package com.kalyancomputers.portal.sharing;

import com.kalyancomputers.portal.common.security.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The admin manages the temporary links. */
@RestController
@RequestMapping("/api/document-links")
@PreAuthorize("hasRole('ADMIN')")
class LinkController {

    private final LinkService service;

    LinkController(LinkService service) {
        this.service = service;
    }

    @GetMapping
    List<LinkResponse> findAll() {
        return service.findAll();
    }

    @PostMapping
    NewLinkResponse create(@Valid @RequestBody NewLinkRequest request, @AuthenticationPrincipal CurrentUser admin) {
        return service.create(request, admin);
    }

    @PostMapping("/{id}/revoke")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revoke(@PathVariable Long id, @AuthenticationPrincipal CurrentUser admin) {
        service.revoke(id, admin);
    }
}
