package com.kalyancomputers.portal.location;

import com.kalyancomputers.portal.common.exception.ApiException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;

/** All places as they are now, for other modules. */
public class AreaTree {

    private final List<DivisionResponse> divisions;

    AreaTree(List<DivisionResponse> divisions) {
        this.divisions = divisions;
    }

    /**
     * Adds the names and leaves out places that a wider chosen place already covers.
     * Refuses places that do not exist.
     */
    public List<NamedArea> resolve(Collection<AreaRef> chosen) {
        Set<AreaRef> unknown = new HashSet<>(chosen);
        List<NamedArea> result = new ArrayList<>();
        for (DivisionResponse division : divisions) {
            boolean divisionChosen = unknown.remove(new AreaRef(AreaLevel.DIVISION, division.id()));
            if (divisionChosen) {
                result.add(NamedArea.of(AreaLevel.DIVISION, division.id(), division.name()));
            }
            for (DivisionResponse.SubDivisionResponse sub : division.subDivisions()) {
                boolean subChosen = unknown.remove(new AreaRef(AreaLevel.SUB_DIVISION, sub.id()));
                if (subChosen && !divisionChosen) {
                    result.add(NamedArea.of(AreaLevel.SUB_DIVISION, sub.id(), sub.name()));
                }
                for (DivisionResponse.TalukaResponse taluka : sub.talukas()) {
                    boolean talukaChosen = unknown.remove(new AreaRef(AreaLevel.TALUKA, taluka.id()));
                    if (talukaChosen && !subChosen && !divisionChosen) {
                        result.add(NamedArea.of(AreaLevel.TALUKA, taluka.id(), taluka.name()));
                    }
                }
            }
        }
        if (!unknown.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "AREA_NOT_FOUND",
                    "A chosen area no longer exists. Reload the page and choose again.");
        }
        return result;
    }

    /** The IDs of all talukas that these areas cover. */
    public Set<Long> talukasIn(Collection<NamedArea> areas) {
        Set<AreaRef> chosen = areas.stream().map(NamedArea::ref).collect(Collectors.toSet());
        return talukas().values().stream()
                .filter(path -> chosen.contains(new AreaRef(AreaLevel.DIVISION, path.divisionId()))
                        || chosen.contains(new AreaRef(AreaLevel.SUB_DIVISION, path.subDivisionId()))
                        || chosen.contains(new AreaRef(AreaLevel.TALUKA, path.talukaId())))
                .map(TalukaPath::talukaId).collect(Collectors.toSet());
    }

    /** Every taluka by its ID. */
    public Map<Long, TalukaPath> talukas() {
        Map<Long, TalukaPath> result = new HashMap<>();
        for (DivisionResponse division : divisions) {
            for (DivisionResponse.SubDivisionResponse sub : division.subDivisions()) {
                for (DivisionResponse.TalukaResponse taluka : sub.talukas()) {
                    result.put(taluka.id(), new TalukaPath(division.id(), division.name(), sub.id(), sub.name(),
                            taluka.id(), taluka.name()));
                }
            }
        }
        return result;
    }
}
