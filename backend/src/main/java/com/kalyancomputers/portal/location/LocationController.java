package com.kalyancomputers.portal.location;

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

/** Every change answers with an empty body. The screen then loads the list again. */
@RestController
@RequestMapping("/api/locations")
@PreAuthorize("hasRole('ADMIN')")
class LocationController {

    private final LocationService service;

    LocationController(LocationService service) {
        this.service = service;
    }

    @GetMapping
    List<DivisionResponse> findAll() {
        return service.findAll();
    }

    @PostMapping("/divisions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void addDivision(@Valid @RequestBody AreaRequest request, @AuthenticationPrincipal CurrentUser user) {
        service.addDivision(request.name(), user.id());
    }

    @PostMapping("/divisions/{id}/sub-divisions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void addSubDivision(@PathVariable Long id, @Valid @RequestBody AreaRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        service.addSubDivision(id, request.name(), user.id());
    }

    @PostMapping("/sub-divisions/{id}/talukas")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void addTaluka(@PathVariable Long id, @Valid @RequestBody AreaRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        service.addTaluka(id, request.name(), user.id());
    }

    @PutMapping("/divisions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void renameDivision(@PathVariable Long id, @Valid @RequestBody AreaRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        service.renameDivision(id, request.name(), user.id());
    }

    @PutMapping("/sub-divisions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void renameSubDivision(@PathVariable Long id, @Valid @RequestBody AreaRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        service.renameSubDivision(id, request.name(), user.id());
    }

    @PutMapping("/talukas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void renameTaluka(@PathVariable Long id, @Valid @RequestBody AreaRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        service.renameTaluka(id, request.name(), user.id());
    }

    @DeleteMapping("/divisions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteDivision(@PathVariable Long id, @AuthenticationPrincipal CurrentUser user) {
        service.deleteDivision(id, user.id());
    }

    @DeleteMapping("/sub-divisions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteSubDivision(@PathVariable Long id, @AuthenticationPrincipal CurrentUser user) {
        service.deleteSubDivision(id, user.id());
    }

    @DeleteMapping("/talukas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteTaluka(@PathVariable Long id, @AuthenticationPrincipal CurrentUser user) {
        service.deleteTaluka(id, user.id());
    }
}
