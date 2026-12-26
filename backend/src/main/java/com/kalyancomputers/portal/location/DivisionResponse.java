package com.kalyancomputers.portal.location;

import java.util.List;

/** A division with everything under it. */
record DivisionResponse(Long id, String name, List<SubDivisionResponse> subDivisions) {

    record SubDivisionResponse(Long id, String name, List<TalukaResponse> talukas) {
    }

    record TalukaResponse(Long id, String name) {
    }
}
