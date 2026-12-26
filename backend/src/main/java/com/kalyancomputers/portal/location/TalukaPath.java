package com.kalyancomputers.portal.location;

/** A taluka with the places above it. */
public record TalukaPath(Long divisionId, String division, Long subDivisionId, String subDivision,
        Long talukaId, String taluka) {
}
