package com.kalyancomputers.portal.location;

import org.springframework.stereotype.Service;

/** The only way for other modules to read places. */
@Service
public class AreaService {

    private final LocationService locations;

    AreaService(LocationService locations) {
        this.locations = locations;
    }

    public AreaTree loadTree() {
        return new AreaTree(locations.findAll());
    }
}
