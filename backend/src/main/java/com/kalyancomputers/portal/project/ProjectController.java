package com.kalyancomputers.portal.project;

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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Admin only, except where a method says otherwise. */
@RestController
@RequestMapping("/api/projects")
@PreAuthorize("hasRole('ADMIN')")
class ProjectController {

    private static final String ADMIN_OR_ENGINEER = "hasAnyRole('ADMIN', 'ENGINEER')";

    private final ProjectService service;

    ProjectController(ProjectService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(ADMIN_OR_ENGINEER)
    List<ProjectResponse> findAll(@AuthenticationPrincipal CurrentUser user) {
        return service.findAll(user);
    }

    @GetMapping("/{id}")
    @PreAuthorize(ADMIN_OR_ENGINEER)
    ProjectResponse findOne(@PathVariable Long id, @AuthenticationPrincipal CurrentUser user) {
        return service.findOne(id, user);
    }

    @PostMapping("/{id}/stages")
    @PreAuthorize(ADMIN_OR_ENGINEER)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void submitStage(@PathVariable Long id, @Valid @RequestBody SubmitStageRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        service.submitStage(id, request, user);
    }

    /** Returns the ID of the new project. */
    @PostMapping
    Long create(@Valid @RequestBody ProjectRequest request, @AuthenticationPrincipal CurrentUser admin) {
        return service.create(request, admin);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable Long id, @Valid @RequestBody ProjectRequest request,
            @AuthenticationPrincipal CurrentUser admin) {
        service.update(id, request, admin);
    }

    @PostMapping("/{id}/correct-date")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void correctDate(@PathVariable Long id, @Valid @RequestBody CorrectDateRequest request,
            @AuthenticationPrincipal CurrentUser admin) {
        service.correctDate(id, request, admin);
    }

    @PostMapping("/{id}/take-back")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void takeBackLastStage(@PathVariable Long id, @Valid @RequestBody TakeBackRequest request,
            @AuthenticationPrincipal CurrentUser admin) {
        service.takeBackLastStage(id, request, admin);
    }

    @PutMapping("/{id}/archived")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setArchived(@PathVariable Long id, @Valid @RequestBody ArchivedRequest request,
            @AuthenticationPrincipal CurrentUser admin) {
        service.setArchived(id, request.archived(), admin);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long id, @AuthenticationPrincipal CurrentUser admin) {
        service.delete(id, admin);
    }
}
