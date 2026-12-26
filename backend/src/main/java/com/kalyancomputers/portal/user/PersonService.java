package com.kalyancomputers.portal.user;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toSet;

import com.kalyancomputers.portal.common.audit.AuditEvent;
import com.kalyancomputers.portal.common.audit.AuditService;
import com.kalyancomputers.portal.common.exception.ApiException;
import com.kalyancomputers.portal.location.AreaRef;
import com.kalyancomputers.portal.location.AreaService;
import com.kalyancomputers.portal.location.AreaTree;
import com.kalyancomputers.portal.location.NamedArea;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Engineers and officers. Every method takes the role, so an ID of another role, or of an admin, is not found. */
@Service
@Transactional
public class PersonService {

    private static final Logger log = LoggerFactory.getLogger(PersonService.class);

    private final UserRepository users;
    private final OfficerAreaRepository officerAreas;
    private final AreaService areaService;
    private final UserLogins logins;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;

    PersonService(UserRepository users, OfficerAreaRepository officerAreas, AreaService areaService,
            UserLogins logins, PasswordEncoder passwordEncoder, AuditService audit) {
        this.users = users;
        this.officerAreas = officerAreas;
        this.areaService = areaService;
        this.logins = logins;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    List<PersonResponse> findAll(Role role) {
        List<User> people = users.findByRoleOrderByFullName(role);
        if (role != Role.OFFICER) {
            return people.stream().map(user -> PersonResponse.of(user, List.of())).toList();
        }
        Map<Long, List<AreaRef>> areasByUser = officerAreas.findAll().stream()
                .collect(groupingBy(OfficerArea::getUserId, mapping(OfficerArea::getArea, toList())));
        AreaTree tree = areaService.loadTree();
        return people.stream()
                .map(user -> PersonResponse.of(user,
                        tree.resolve(areasByUser.getOrDefault(user.getId(), List.of()))))
                .toList();
    }

    /** The areas of an officer, as they are now. Each covers everything under it. */
    @Transactional(readOnly = true)
    public List<NamedArea> findAreas(Long officerId) {
        return areaService.loadTree().resolve(currentAreas(officerId));
    }

    TemporaryPasswordResponse add(Role role, NewPersonRequest request, Long adminId) {
        if (users.existsByUsername(request.username())) {
            throw conflict("USERNAME_TAKEN", "The username " + request.username() + " is already used.");
        }
        List<NamedArea> areas = checkAreas(role, request.details());
        refuseUsedEmail(request.details().email(), null);
        String password = TemporaryPasswords.create();
        User user = new User(request.username(), passwordEncoder.encode(password), request.details().fullName(), role);
        user.requirePasswordChange();
        applyDetails(user, request.details());
        saveNow(user);
        saveAreas(user.getId(), areas);
        record(AuditEvent.USER_CREATED, user, adminId, role.name() + describe(areas));
        return new TemporaryPasswordResponse(user.getUsername(), password);
    }

    void update(Role role, Long id, PersonDetails details, Long adminId) {
        User user = find(role, id);
        List<NamedArea> areas = checkAreas(role, details);
        refuseUsedEmail(details.email(), id);
        applyDetails(user, details);
        saveNow(user);
        record(AuditEvent.USER_UPDATED, user, adminId, "");
        Set<AreaRef> wanted = areas.stream().map(NamedArea::ref).collect(toSet());
        if (role == Role.OFFICER && !wanted.equals(Set.copyOf(currentAreas(id)))) {
            officerAreas.deleteAllOf(id);
            saveAreas(id, areas);
            record(AuditEvent.OFFICER_AREAS_CHANGED, user, adminId, describe(areas).strip());
        }
    }

    TemporaryPasswordResponse resetPassword(Role role, Long id, Long adminId) {
        User user = find(role, id);
        String password = TemporaryPasswords.create();
        user.changePassword(passwordEncoder.encode(password));
        user.requirePasswordChange();
        logins.endAll(id);
        logins.unblock(id);
        record(AuditEvent.USER_PASSWORD_RESET, user, adminId, "all logins ended");
        return new TemporaryPasswordResponse(user.getUsername(), password);
    }

    void setActive(Role role, Long id, boolean active, Long adminId) {
        User user = find(role, id);
        if (user.isEnabled() == active) {
            return;
        }
        user.setEnabled(active);
        if (!active) {
            logins.endAll(id);
        }
        record(active ? AuditEvent.USER_ACTIVATED : AuditEvent.USER_DEACTIVATED, user, adminId, "");
    }

    /** The foreign key of audit_log refuses this for everyone who has ever tried to sign in. */
    void delete(Role role, Long id, Long adminId) {
        User user = find(role, id);
        try {
            officerAreas.deleteAllOf(id);
            users.delete(user);
            users.flush();
        } catch (DataIntegrityViolationException e) {
            if (String.valueOf(e.getMostSpecificCause().getMessage()).contains("fk_projects_engineer")) {
                throw conflict("USER_HAS_PROJECTS", user.getFullName()
                        + " is assigned to a project and cannot be deleted. Assign another engineer first.");
            }
            throw conflict("USER_HAS_HISTORY", user.getFullName()
                    + " has already used the portal and cannot be deleted. Set them inactive instead.");
        }
        record(AuditEvent.USER_DELETED, user, adminId, user.getUsername());
    }

    /** At least one area is needed on every save, so an officer can never end up without any. */
    private List<NamedArea> checkAreas(Role role, PersonDetails details) {
        if (role != Role.OFFICER) {
            return List.of();
        }
        if (details.areas().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "AREA_REQUIRED",
                    "Choose at least one area for the officer.");
        }
        return areaService.loadTree().resolve(details.areas());
    }

    private List<AreaRef> currentAreas(Long userId) {
        return officerAreas.findByUserId(userId).stream().map(OfficerArea::getArea).toList();
    }

    private void saveAreas(Long userId, List<NamedArea> areas) {
        try {
            officerAreas.saveAllAndFlush(areas.stream().map(area -> new OfficerArea(userId, area.ref())).toList());
        } catch (DataIntegrityViolationException e) {
            throw changedMeanwhile();
        }
    }

    private void saveNow(User user) {
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw changedMeanwhile();
        }
    }

    private void refuseUsedEmail(String email, Long ownId) {
        if (email != null && users.findByEmail(email).filter(other -> !other.getId().equals(ownId)).isPresent()) {
            throw conflict("EMAIL_TAKEN", "The email address " + email + " is already used by someone else.");
        }
    }

    private static void applyDetails(User user, PersonDetails details) {
        user.changeDetails(details.fullName(), details.designation(), details.email(), details.phone());
    }

    private User find(Role role, Long id) {
        return users.findByIdForUpdate(id).filter(user -> user.getRole() == role)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND",
                        "This person no longer exists. Reload the page."));
    }

    private static String describe(List<NamedArea> areas) {
        return areas.isEmpty() ? "" : " areas: " + areas.stream().map(NamedArea::label).collect(joining(", "));
    }

    private void record(AuditEvent event, User user, Long adminId, String detail) {
        audit.record(event, adminId, "USER", user.getId(), detail);
        log.info("{} id={} {}", event, user.getId(), detail);
    }

    private static ApiException changedMeanwhile() {
        return conflict("LIST_CHANGED", "Something was changed at the same moment. Reload the page and try again.");
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}
