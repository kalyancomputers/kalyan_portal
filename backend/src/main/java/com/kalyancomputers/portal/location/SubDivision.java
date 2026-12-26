package com.kalyancomputers.portal.location;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "sub_divisions")
class SubDivision extends Area {

    private Long divisionId;

    protected SubDivision() {
    }

    SubDivision(Long divisionId, String name) {
        super(name);
        this.divisionId = divisionId;
    }

    Long getDivisionId() {
        return divisionId;
    }
}
