package com.kalyancomputers.portal.user;

import com.kalyancomputers.portal.common.security.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;

/** The same actions for engineers and officers. The subclasses give the address and the role. */
@PreAuthorize("hasRole('ADMIN')")
abstract class PersonController {

    private final PersonService service;
    private final Role role;

    PersonController(PersonService service, Role role) {
        this.service = service;
        this.role = role;
    }

    @GetMapping
    List<PersonResponse> findAll() {
        return service.findAll(role);
    }

    @PostMapping
    TemporaryPasswordResponse add(@Valid @RequestBody NewPersonRequest request,
            @AuthenticationPrincipal CurrentUser admin) {
        return service.add(role, request, admin.id());
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable Long id, @Valid @RequestBody PersonDetails details,
            @AuthenticationPrincipal CurrentUser admin) {
        service.update(role, id, details, admin.id());
    }

    @PostMapping("/{id}/reset-password")
    TemporaryPasswordResponse resetPassword(@PathVariable Long id, @AuthenticationPrincipal CurrentUser admin) {
        return service.resetPassword(role, id, admin.id());
    }

    @PutMapping("/{id}/active")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setActive(@PathVariable Long id, @Valid @RequestBody ActiveRequest request,
            @AuthenticationPrincipal CurrentUser admin) {
        service.setActive(role, id, request.active(), admin.id());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long id, @AuthenticationPrincipal CurrentUser admin) {
        service.delete(role, id, admin.id());
    }
}
