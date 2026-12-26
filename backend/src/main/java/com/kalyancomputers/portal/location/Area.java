package com.kalyancomputers.portal.location;

import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

/** What divisions, sub divisions and talukas have in common. */
@MappedSuperclass
abstract class Area {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;

    protected Area() {
    }

    Area(String name) {
        this.name = name;
    }

    void rename(String newName) {
        this.name = newName;
    }

    Long getId() {
        return id;
    }

    String getName() {
        return name;
    }
}
