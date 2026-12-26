package com.kalyancomputers.portal.location;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "talukas")
class Taluka extends Area {

    private Long subDivisionId;

    protected Taluka() {
    }

    Taluka(Long subDivisionId, String name) {
        super(name);
        this.subDivisionId = subDivisionId;
    }

    Long getSubDivisionId() {
        return subDivisionId;
    }
}
