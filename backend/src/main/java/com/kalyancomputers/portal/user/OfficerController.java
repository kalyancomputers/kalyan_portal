package com.kalyancomputers.portal.user;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/officers")
@PreAuthorize("hasRole('ADMIN')")
class OfficerController extends PersonController {

    OfficerController(PersonService service) {
        super(service, Role.OFFICER);
    }
}
