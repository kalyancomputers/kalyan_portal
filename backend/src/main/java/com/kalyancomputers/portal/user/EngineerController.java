package com.kalyancomputers.portal.user;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/engineers")
@PreAuthorize("hasRole('ADMIN')")
class EngineerController extends PersonController {

    EngineerController(PersonService service) {
        super(service, Role.ENGINEER);
    }
}
