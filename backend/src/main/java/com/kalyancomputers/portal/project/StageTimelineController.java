package com.kalyancomputers.portal.project;

import com.kalyancomputers.portal.common.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stage-timelines")
@PreAuthorize("hasRole('ADMIN')")
class StageTimelineController {

    record Changes(@NotNull @Valid List<@NotNull @Valid ExpectedDays> timelines) {
    }

    private final ProjectService service;

    StageTimelineController(ProjectService service) {
        this.service = service;
    }

    @GetMapping
    List<ExpectedDays> findAll() {
        return service.findExpectedDays();
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void change(@Valid @RequestBody Changes changes, @AuthenticationPrincipal CurrentUser admin) {
        service.changeExpectedDays(changes.timelines(), admin);
    }
}
