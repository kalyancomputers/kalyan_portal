package com.kalyancomputers.portal.user;

import com.kalyancomputers.portal.location.AreaLevel;
import com.kalyancomputers.portal.location.AreaRef;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Exactly one of the three places is set. */
@Entity
@Table(name = "officer_areas")
class OfficerArea {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private Long divisionId;
    private Long subDivisionId;
    private Long talukaId;

    protected OfficerArea() {
    }

    OfficerArea(Long userId, AreaRef area) {
        this.userId = userId;
        switch (area.level()) {
            case DIVISION -> this.divisionId = area.id();
            case SUB_DIVISION -> this.subDivisionId = area.id();
            case TALUKA -> this.talukaId = area.id();
        }
    }

    Long getUserId() {
        return userId;
    }

    AreaRef getArea() {
        if (divisionId != null) {
            return new AreaRef(AreaLevel.DIVISION, divisionId);
        }
        return subDivisionId != null
                ? new AreaRef(AreaLevel.SUB_DIVISION, subDivisionId) : new AreaRef(AreaLevel.TALUKA, talukaId);
    }
}
