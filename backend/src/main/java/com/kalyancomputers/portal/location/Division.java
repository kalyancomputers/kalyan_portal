package com.kalyancomputers.portal.location;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "divisions")
class Division extends Area {

    protected Division() {
    }

    Division(String name) {
        super(name);
    }
}
