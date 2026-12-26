package com.kalyancomputers.portal.project;

import static java.util.Comparator.comparing;
import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;

import com.kalyancomputers.portal.common.audit.AuditEvent;
import com.kalyancomputers.portal.common.audit.AuditService;
import com.kalyancomputers.portal.common.exception.ApiException;
import com.kalyancomputers.portal.common.security.CurrentUser;
import com.kalyancomputers.portal.location.AreaService;
import com.kalyancomputers.portal.location.AreaTree;
import com.kalyancomputers.portal.location.TalukaPath;
import com.kalyancomputers.portal.user.PersonService;
import com.kalyancomputers.portal.user.Role;
import com.kalyancomputers.portal.user.User;
import com.kalyancomputers.portal.user.UserRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** An engineer only ever reaches their own projects here. Everything else is not found for them. */
@Service
@Transactional
public class ProjectService {

    private static final Logger log = LoggerFactory.getLogger(ProjectService.class);
    /** Decides which day "today" is. The server and the database run on UTC. */
    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final LocalDate EARLIEST_DATE = LocalDate.of(2000, 1, 1);

    private final ProjectRepository projects;
    private final ProjectStageRepository stages;
    private final StageTimelineRepository timelines;
    private final ProjectDocuments documents;
    private final UserRepository users;
    private final PersonService people;
    private final AreaService areas;
    private final AuditService audit;
    private final Clock clock;

    ProjectService(ProjectRepository projects, ProjectStageRepository stages, StageTimelineRepository timelines,
            ProjectDocuments documents, UserRepository users, PersonService people,
            AreaService areas, AuditService audit, Clock clock) {
        this.projects = projects;
        this.stages = stages;
        this.timelines = timelines;
        this.documents = documents;
        this.users = users;
        this.people = people;
        this.areas = areas;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    List<ProjectResponse> findAll(CurrentUser user) {
        return describe(isAdmin(user) ? projects.findAllByOrderByCode()
                : projects.findByEngineerIdAndArchivedFalseOrderByCode(user.id()), user);
    }

    @Transactional(readOnly = true)
    ProjectResponse findOne(Long id, CurrentUser user) {
        Project project = projects.findById(id).filter(found -> maySee(found, user))
                .orElseThrow(ProjectService::notFound);
        return describe(List.of(project), user).getFirst();
    }

    Long create(ProjectRequest request, CurrentUser admin) {
        int year = today().getYear();
        projects.takeNextNumber(year);
        String code = "KC-%d-%03d".formatted(year, projects.lastNumber(year));
        Project project = new Project(code, request.name(), request.talukaId());
        saveNow(project);
        record(AuditEvent.PROJECT_CREATED, project, admin, request.name());
        allotIfGiven(project, request, admin);
        return project.getId();
    }

    void update(Long id, ProjectRequest request, CurrentUser admin) {
        Project project = findForChange(id, admin);
        LocalDate allottedOn = submitted(id).get(Stage.DATE_ALLOTTED);
        String before = project.getName() + ", taluka " + project.getTalukaId();
        project.changeDetails(request.name(), request.talukaId());
        saveNow(project);
        String after = project.getName() + ", taluka " + project.getTalukaId();
        if (!before.equals(after)) {
            record(AuditEvent.PROJECT_UPDATED, project, admin, before + " -> " + after);
        }
        if (allottedOn == null) {
            allotIfGiven(project, request, admin);
            return;
        }
        if (request.allottedOn() != null && !request.allottedOn().equals(allottedOn)) {
            throw badRequest("DATE_FIXED", "Change the allotment date with \"Admin correction\" on the project page.");
        }
        if (request.engineerId() == null) {
            throw badRequest("ENGINEER_REQUIRED", "Select an engineer.");
        }
        if (!request.engineerId().equals(project.getEngineerId())) {
            Long previous = project.getEngineerId();
            assign(project, request.engineerId());
            record(AuditEvent.PROJECT_ENGINEER_CHANGED, project, admin,
                    "engineer " + previous + " -> " + request.engineerId());
        }
    }

    void submitStage(Long id, SubmitStageRequest request, CurrentUser user) {
        Project project = findForChange(id, user);
        Stage stage = request.stage();
        if (!isAdmin(user) && !stage.isForEngineer()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ADMIN_ONLY",
                    "Only the admin can submit \"" + stage.label() + "\".");
        }
        if (!stage.needsOnlyADate()) {
            throw badRequest("MORE_NEEDED", "\"" + stage.label() + "\" cannot be submitted with a date alone.");
        }
        submit(project, stage, request.doneOn(), findDoneBefore(stage, id), user);
    }

    /** For documents: also answers for officers, who cannot use the project screens. Empty when not allowed. */
    @Transactional(readOnly = true)
    public Optional<ProjectSummary> findForDocuments(Long id, CurrentUser user) {
        return summarize(projects.findById(id).stream(), user).stream().findFirst();
    }

    /** For documents: every project whose documents this user may see. */
    @Transactional(readOnly = true)
    public List<ProjectSummary> findAllForDocuments(CurrentUser user) {
        return summarize(projects.findAllByOrderByCode().stream(), user);
    }

    /** For temporary links, which are opened without a login. */
    @Transactional(readOnly = true)
    public Optional<ProjectRef> findNotArchived(Long id) {
        return projects.findById(id).filter(project -> !project.isArchived()).map(ProjectRef::of);
    }

    public ProjectRef checkNotArchived(Long id, CurrentUser admin) {
        return ProjectRef.of(findForChange(id, admin));
    }

    public ProjectRef checkAllotted(Long id, CurrentUser admin) {
        Project project = findForChange(id, admin);
        if (submitted(id).isEmpty()) {
            throw conflict("NOT_ALLOTTED", "Enter the date allotted and the engineer before adding the allotment PDF.");
        }
        return ProjectRef.of(project);
    }

    /** Whether the TS order could be submitted now. */
    public ProjectRef checkTsOrder(Long id, LocalDate orderDate, CurrentUser admin) {
        Project project = findForChange(id, admin);
        checkDate(Stage.TS_ORDER, orderDate, findDoneBefore(Stage.TS_ORDER, id));
        return ProjectRef.of(project);
    }

    /** The caller saves the PDF in the same transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void submitTsOrder(Long id, LocalDate orderDate, CurrentUser admin) {
        Project project = findForChange(id, admin);
        submit(project, Stage.TS_ORDER, orderDate, findDoneBefore(Stage.TS_ORDER, id), admin);
    }

    void correctDate(Long id, CorrectDateRequest request, CurrentUser admin) {
        Project project = findForChange(id, admin);
        ProjectStage stage = findSubmitted(id, request.stage());
        checkDate(request.stage(), request.doneOn(), submitted(id));
        LocalDate before = stage.getDoneOn();
        stage.correctDate(request.doneOn());
        record(AuditEvent.STAGE_DATE_CORRECTED, project, admin, request.stage() + " " + before + " -> "
                + request.doneOn() + ", reason: " + request.reason());
    }

    void moveBack(Long id, MoveBackRequest request, CurrentUser admin) {
        Project project = findForChange(id, admin);
        Stage target = request.stage();
        if (target != null) {
            findSubmitted(id, target);
        }
        List<ProjectStage> removed = stages.findByProjectIdIn(List.of(id)).stream()
                .filter(stage -> target == null || stage.getStage().compareTo(target) > 0)
                .sorted(comparing(ProjectStage::getStage)).toList();
        if (removed.isEmpty()) {
            throw conflict("NOTHING_TO_MOVE_BACK", "The project is already at this stage. Reload the page.");
        }
        stages.deleteAll(removed);
        documents.markReplaced(ProjectRef.of(project), removed.stream().map(ProjectStage::getStage).collect(toSet()),
                admin);
        String detail = "to " + (target == null ? ProjectStatus.PENDING : target) + ", removed "
                + removed.stream().map(stage -> stage.getStage() + " " + stage.getDoneOn()).collect(joining(", "));
        if (target == null) {
            detail += ", engineer " + project.getEngineerId();
            project.assignEngineer(null);
        }
        record(AuditEvent.PROJECT_MOVED_BACK, project, admin, detail + ", reason: " + request.reason());
    }

    void setArchived(Long id, boolean archived, CurrentUser admin) {
        Project project = findLocked(id, admin);
        if (project.isArchived() == archived) {
            return;
        }
        if (archived && submitted(id).isEmpty() && !documents.exist(id)) {
            throw conflict("STILL_PENDING", "A pending project can be deleted, so it is not archived.");
        }
        project.setArchived(archived);
        record(archived ? AuditEvent.PROJECT_ARCHIVED : AuditEvent.PROJECT_RESTORED, project, admin, "");
    }

    void delete(Long id, CurrentUser admin) {
        Project project = findForChange(id, admin);
        if (!submitted(id).isEmpty()) {
            throw conflict("ALREADY_ALLOTTED",
                    project.getCode() + " is already allotted and cannot be deleted. Archive it instead.");
        }
        if (documents.exist(id)) {
            throw conflict("HAS_DOCUMENTS",
                    project.getCode() + " has documents and cannot be deleted. Archive it instead.");
        }
        projects.delete(project);
        record(AuditEvent.PROJECT_DELETED, project, admin, project.getName());
    }

    @Transactional(readOnly = true)
    List<ExpectedDays> findExpectedDays() {
        return expectedDays().entrySet().stream()
                .map(entry -> new ExpectedDays(entry.getKey(), entry.getValue())).toList();
    }

    void changeExpectedDays(List<ExpectedDays> changes, CurrentUser admin) {
        for (ExpectedDays change : changes) {
            StageTimeline timeline = timelines.findById(change.stage())
                    .orElseThrow(() -> badRequest("NO_TIMELINE", "This stage has no expected days."));
            if (timeline.getExpectedDays() != change.days()) {
                String detail = change.stage() + " " + timeline.getExpectedDays() + " -> " + change.days() + " days";
                timeline.setExpectedDays(change.days());
                audit.record(AuditEvent.STAGE_TIMELINE_CHANGED, admin.id(), "STAGE_TIMELINE", null, detail);
                log.info("{} {}", AuditEvent.STAGE_TIMELINE_CHANGED, detail);
            }
        }
    }

    private List<ProjectResponse> describe(List<Project> found, CurrentUser user) {
        Map<Long, List<ProjectStage>> stagesByProject = stages
                .findByProjectIdIn(found.stream().map(Project::getId).toList()).stream()
                .collect(groupingBy(ProjectStage::getProjectId));
        Map<Long, TalukaPath> talukas = areas.loadTree().talukas();
        Map<Long, String> engineers = users.findByRoleOrderByFullName(Role.ENGINEER).stream()
                .collect(toMap(User::getId, User::getFullName));
        Map<Stage, Integer> expectedDays = expectedDays();
        Set<Long> withDocuments = documents.findProjectsWithDocuments();
        LocalDate today = today();
        return found.stream()
                .map(project -> ProjectResponse.of(project, talukas.get(project.getTalukaId()),
                        project.getEngineerId() == null ? null : engineers.get(project.getEngineerId()),
                        datesOf(stagesByProject.getOrDefault(project.getId(), List.of())),
                        expectedDays, today, isAdmin(user), withDocuments.contains(project.getId())))
                .toList();
    }

    private List<ProjectSummary> summarize(Stream<Project> found, CurrentUser user) {
        AreaTree tree = areas.loadTree();
        // Read now and not at the login, so that a changed area counts at once
        Set<Long> officerTalukas = user.role() == Role.OFFICER
                ? tree.talukasIn(people.findAreas(user.id())) : Set.of();
        List<Project> visible = found.filter(project -> maySee(project, user)
                || (!project.isArchived() && officerTalukas.contains(project.getTalukaId()))).toList();
        Map<Long, Long> stagesDone = stages.findByProjectIdIn(visible.stream().map(Project::getId).toList()).stream()
                .collect(groupingBy(ProjectStage::getProjectId, counting()));
        Map<Long, TalukaPath> talukas = tree.talukas();
        return visible.stream().map(project -> {
            TalukaPath place = talukas.get(project.getTalukaId());
            return new ProjectSummary(project.getId(), project.getCode(), project.getName(), place.division(),
                    place.subDivision(), place.taluka(),
                    ProjectStatus.afterStages(stagesDone.getOrDefault(project.getId(), 0L).intValue()),
                    project.isArchived());
        }).toList();
    }

    private void allotIfGiven(Project project, ProjectRequest request, CurrentUser admin) {
        if (request.allottedOn() == null && request.engineerId() == null) {
            return;
        }
        if (request.allottedOn() == null || request.engineerId() == null) {
            throw badRequest("ALLOTMENT_INCOMPLETE", "Enter the date allotted and the engineer together, or neither.");
        }
        assign(project, request.engineerId());
        submit(project, Stage.DATE_ALLOTTED, request.allottedOn(), Map.of(), admin);
    }

    private void assign(Project project, Long engineerId) {
        // The lock keeps the engineer from being set inactive or deleted at the same moment
        users.findByIdForUpdate(engineerId).filter(user -> user.getRole() == Role.ENGINEER && user.isEnabled())
                .orElseThrow(() -> conflict("ENGINEER_NOT_AVAILABLE",
                        "This engineer is inactive or no longer exists. Select another one."));
        project.assignEngineer(engineerId);
    }

    private void submit(Project project, Stage stage, LocalDate doneOn, Map<Stage, LocalDate> done,
            CurrentUser user) {
        checkDate(stage, doneOn, done);
        stages.save(new ProjectStage(project.getId(), stage, doneOn, user.id(), clock.instant()));
        record(AuditEvent.STAGE_SUBMITTED, project, user, stage + " " + doneOn
                + (stage == Stage.DATE_ALLOTTED ? ", engineer " + project.getEngineerId() : ""));
    }

    /** Refuses the stage when it is already submitted or not the next one. */
    private Map<Stage, LocalDate> findDoneBefore(Stage stage, Long projectId) {
        Map<Stage, LocalDate> done = submitted(projectId);
        if (done.containsKey(stage)) {
            throw conflict("ALREADY_SUBMITTED", "\"" + stage.label() + "\" is already submitted. Reload the page.");
        }
        if (stage.ordinal() != done.size()) {
            throw conflict("WRONG_ORDER", "\"" + Stage.values()[done.size()].label() + "\" must be submitted first.");
        }
        return done;
    }

    private void checkDate(Stage stage, LocalDate date, Map<Stage, LocalDate> done) {
        if (date.isAfter(today())) {
            throw badRequest("DATE_IN_FUTURE", "The date cannot be in the future.");
        }
        if (date.isBefore(EARLIEST_DATE)) {
            throw badRequest("DATE_TOO_OLD", "Check the year of the date.");
        }
        Stage before = stage.ordinal() == 0 ? null : Stage.values()[stage.ordinal() - 1];
        if (before != null && done.containsKey(before) && date.isBefore(done.get(before))) {
            throw badRequest("DATE_TOO_EARLY", "The date cannot be before \"" + before.label() + "\".");
        }
        Stage after = stage == Stage.RECEIVED ? null : Stage.values()[stage.ordinal() + 1];
        if (after != null && done.containsKey(after) && date.isAfter(done.get(after))) {
            throw badRequest("DATE_TOO_LATE", "The date cannot be after \"" + after.label() + "\".");
        }
    }

    private Project findForChange(Long id, CurrentUser user) {
        Project project = findLocked(id, user);
        if (project.isArchived()) {
            throw conflict("ARCHIVED", project.getCode() + " is archived. Restore it before changing it.");
        }
        return project;
    }

    private Project findLocked(Long id, CurrentUser user) {
        return projects.findByIdForUpdate(id).filter(project -> maySee(project, user))
                .orElseThrow(ProjectService::notFound);
    }

    private ProjectStage findSubmitted(Long projectId, Stage stage) {
        return stages.findByProjectIdIn(List.of(projectId)).stream().filter(found -> found.getStage() == stage)
                .findFirst().orElseThrow(() -> conflict("NOT_SUBMITTED",
                        "\"" + stage.label() + "\" is not submitted. Reload the page."));
    }

    private Map<Stage, LocalDate> submitted(Long projectId) {
        return datesOf(stages.findByProjectIdIn(List.of(projectId)));
    }

    private static Map<Stage, LocalDate> datesOf(List<ProjectStage> submitted) {
        Map<Stage, LocalDate> dates = new EnumMap<>(Stage.class);
        submitted.forEach(stage -> dates.put(stage.getStage(), stage.getDoneOn()));
        return dates;
    }

    private Map<Stage, Integer> expectedDays() {
        Map<Stage, Integer> days = new EnumMap<>(Stage.class);
        timelines.findAll().forEach(timeline -> days.put(timeline.getStage(), timeline.getExpectedDays()));
        return days;
    }

    private void saveNow(Project project) {
        try {
            projects.saveAndFlush(project);
        } catch (DataIntegrityViolationException e) {
            throw conflict("TALUKA_NOT_FOUND", "The chosen taluka no longer exists. Reload the page and choose again.");
        }
    }

    /** For the project screens. Officers have none. */
    private static boolean maySee(Project project, CurrentUser user) {
        return isAdmin(user) || (!project.isArchived() && Objects.equals(project.getEngineerId(), user.id()));
    }

    private static boolean isAdmin(CurrentUser user) {
        return user.role() == Role.ADMIN;
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(INDIA));
    }

    private void record(AuditEvent event, Project project, CurrentUser user, String detail) {
        audit.record(event, user.id(), "PROJECT", project.getId(), project.getCode() + " " + detail);
        log.info("{} {} id={} {}", event, project.getCode(), project.getId(), detail);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND",
                "This project does not exist or is not assigned to you.");
    }

    private static ApiException badRequest(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}
