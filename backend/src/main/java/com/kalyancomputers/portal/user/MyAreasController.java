package com.kalyancomputers.portal.user;

import com.kalyancomputers.portal.common.security.CurrentUser;
import com.kalyancomputers.portal.location.NamedArea;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The areas of the officer who asks. */
@RestController
@PreAuthorize("hasRole('OFFICER')")
class MyAreasController {

    private final PersonService service;

    MyAreasController(PersonService service) {
        this.service = service;
    }

    @GetMapping("/api/my-areas")
    List<NamedArea> myAreas(@AuthenticationPrincipal CurrentUser officer) {
        return service.findAreas(officer.id());
    }
}
