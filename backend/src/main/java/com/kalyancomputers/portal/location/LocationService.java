package com.kalyancomputers.portal.location;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;

import com.kalyancomputers.portal.common.audit.AuditEvent;
import com.kalyancomputers.portal.common.audit.AuditService;
import com.kalyancomputers.portal.common.exception.ApiException;
import com.kalyancomputers.portal.location.DivisionResponse.SubDivisionResponse;
import com.kalyancomputers.portal.location.DivisionResponse.TalukaResponse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class LocationService {

    private static final Logger log = LoggerFactory.getLogger(LocationService.class);
    private static final Sort BY_NAME = Sort.by("name");

    private final DivisionRepository divisions;
    private final SubDivisionRepository subDivisions;
    private final TalukaRepository talukas;
    private final AuditService audit;

    LocationService(DivisionRepository divisions, SubDivisionRepository subDivisions, TalukaRepository talukas,
            AuditService audit) {
        this.divisions = divisions;
        this.subDivisions = subDivisions;
        this.talukas = talukas;
        this.audit = audit;
    }

    /** Everything at once: there are only a few hundred areas at most. */
    @Transactional(readOnly = true)
    List<DivisionResponse> findAll() {
        Map<Long, List<TalukaResponse>> talukasBySubDivision = talukas.findAll(BY_NAME).stream()
                .collect(groupingBy(Taluka::getSubDivisionId, mapping(
                        taluka -> new TalukaResponse(taluka.getId(), taluka.getName()),
                        toList())));
        Map<Long, List<SubDivision>> subDivisionsByDivision = subDivisions.findAll(BY_NAME).stream()
                .collect(groupingBy(SubDivision::getDivisionId));
        return divisions.findAll(BY_NAME).stream()
                .map(division -> new DivisionResponse(division.getId(), division.getName(),
                        subDivisionsByDivision.getOrDefault(division.getId(), List.of()).stream()
                                .map(sub -> new SubDivisionResponse(sub.getId(), sub.getName(),
                                        talukasBySubDivision.getOrDefault(sub.getId(), List.of())))
                                .toList()))
                .toList();
    }

    void addDivision(String name, Long userId) {
        refuseIfTaken(divisions.findByName(name), null, name);
        add(divisions, new Division(name), userId);
    }

    void addSubDivision(Long divisionId, String name, Long userId) {
        find(divisions, divisionId);
        refuseIfTaken(subDivisions.findByDivisionIdAndName(divisionId, name), null, name);
        add(subDivisions, new SubDivision(divisionId, name), userId);
    }

    void addTaluka(Long subDivisionId, String name, Long userId) {
        find(subDivisions, subDivisionId);
        refuseIfTaken(talukas.findBySubDivisionIdAndName(subDivisionId, name), null, name);
        add(talukas, new Taluka(subDivisionId, name), userId);
    }

    void renameDivision(Long id, String name, Long userId) {
        Division division = find(divisions, id);
        refuseIfTaken(divisions.findByName(name), id, name);
        rename(divisions, division, name, userId);
    }

    void renameSubDivision(Long id, String name, Long userId) {
        SubDivision subDivision = find(subDivisions, id);
        refuseIfTaken(subDivisions.findByDivisionIdAndName(subDivision.getDivisionId(), name), id, name);
        rename(subDivisions, subDivision, name, userId);
    }

    void renameTaluka(Long id, String name, Long userId) {
        Taluka taluka = find(talukas, id);
        refuseIfTaken(talukas.findBySubDivisionIdAndName(taluka.getSubDivisionId(), name), id, name);
        rename(talukas, taluka, name, userId);
    }

    void deleteDivision(Long id, Long userId) {
        Division division = find(divisions, id);
        if (subDivisions.existsByDivisionId(id)) {
            throw conflict("AREA_IN_USE", division.getName() + " still has sub divisions. Delete them first.");
        }
        delete(divisions, division, userId);
    }

    void deleteSubDivision(Long id, Long userId) {
        SubDivision subDivision = find(subDivisions, id);
        if (talukas.existsBySubDivisionId(id)) {
            throw conflict("AREA_IN_USE", subDivision.getName() + " still has talukas. Delete them first.");
        }
        delete(subDivisions, subDivision, userId);
    }

    void deleteTaluka(Long id, Long userId) {
        delete(talukas, find(talukas, id), userId);
    }

    private <T extends Area> void add(JpaRepository<T, Long> repository, T area, Long userId) {
        saveNow(repository, area);
        record(AuditEvent.LOCATION_CREATED, area, userId, area.getName());
    }

    private <T extends Area> void rename(JpaRepository<T, Long> repository, T area, String name, Long userId) {
        String detail = area.getName() + " -> " + name;
        area.rename(name);
        saveNow(repository, area);
        record(AuditEvent.LOCATION_RENAMED, area, userId, detail);
    }

    private <T extends Area> void delete(JpaRepository<T, Long> repository, T area, Long userId) {
        try {
            repository.delete(area);
            repository.flush();
        } catch (DataIntegrityViolationException e) {
            // A foreign key of another table, for example a project
            throw conflict("AREA_IN_USE", area.getName() + " is still in use and cannot be deleted.");
        }
        record(AuditEvent.LOCATION_DELETED, area, userId, area.getName());
    }

    /** Writes to the database at once, so that a clash with a change made at the same moment is reported here. */
    private static <T extends Area> void saveNow(JpaRepository<T, Long> repository, T area) {
        try {
            repository.saveAndFlush(area);
        } catch (DataIntegrityViolationException e) {
            throw conflict("LIST_CHANGED", "Someone else has just changed this list. Reload the page and try again.");
        }
    }

    private void record(AuditEvent event, Area area, Long userId, String detail) {
        String type = switch (area) {
            case Division d -> "DIVISION";
            case SubDivision s -> "SUB_DIVISION";
            case Taluka t -> "TALUKA";
            default -> throw new IllegalArgumentException(area.getClass().getName());
        };
        audit.record(event, userId, type, area.getId(), detail);
        log.info("{} {} id={} {}", event, type, area.getId(), detail);
    }

    private static <T extends Area> T find(JpaRepository<T, Long> repository, Long id) {
        return repository.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND",
                "This entry no longer exists. Reload the page."));
    }

    /** The database ignores capital letters, so "anand" and "Anand" are the same name. */
    private static void refuseIfTaken(Optional<? extends Area> sameName, Long ownId, String name) {
        if (sameName.isPresent() && !sameName.get().getId().equals(ownId)) {
            throw conflict("NAME_TAKEN", name + " already exists in this list.");
        }
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}
