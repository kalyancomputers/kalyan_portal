package com.kalyancomputers.portal.project;

import com.kalyancomputers.portal.location.TalukaPath;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * @param stages always all seven, in order
 * @param nextStage empty when the project is finished
 * @param canSubmitNext whether the user who asked may submit the next stage now
 * @param canDelete only for a project that is pending and has no documents
 * @param totalDays from the allotment until today, or until it was received
 */
record ProjectResponse(Long id, String code, String name, TalukaPath place, Long engineerId, String engineer,
        ProjectStatus status, boolean archived, List<StageResponse> stages, int stagesDone, Stage nextStage,
        boolean canSubmitNext, boolean canDelete, long delayedByDays, Long totalDays) {

    /**
     * @param doneOn empty when not submitted yet
     * @param days taken, or so far for the next stage
     */
    record StageResponse(Stage stage, LocalDate doneOn, Long days, Integer expectedDays) {
    }

    static ProjectResponse of(Project project, TalukaPath place, String engineer, Map<Stage, LocalDate> done,
            Map<Stage, Integer> expectedDays, LocalDate today, boolean admin, boolean hasDocuments) {
        List<StageResponse> stages = new ArrayList<>();
        Stage next = null;
        LocalDate previous = null;
        long delayedBy = 0;
        for (Stage stage : Stage.values()) {
            LocalDate doneOn = done.get(stage);
            Integer expected = expectedDays.get(stage);
            LocalDate until = doneOn;
            if (doneOn == null && next == null) {
                next = stage;
                until = today;
            }
            Long days = previous == null || until == null ? null : ChronoUnit.DAYS.between(previous, until);
            if (stage == next && days != null && expected != null && !project.isArchived()) {
                delayedBy = Math.max(0, days - expected);
            }
            stages.add(new StageResponse(stage, doneOn, days, expected));
            previous = doneOn;
        }
        LocalDate start = done.get(Stage.DATE_ALLOTTED);
        Long totalDays = start == null ? null
                : ChronoUnit.DAYS.between(start, next == null ? done.get(Stage.RECEIVED) : today);
        boolean canSubmitNext = next != null && next.needsOnlyADate() && !project.isArchived()
                && (admin || next.isForEngineer());
        boolean canDelete = admin && done.isEmpty() && !hasDocuments && !project.isArchived();
        return new ProjectResponse(project.getId(), project.getCode(), project.getName(), place,
                project.getEngineerId(), engineer, ProjectStatus.afterStages(done.size()), project.isArchived(),
                stages, done.size(), next, canSubmitNext, canDelete, delayedBy, totalDays);
    }
}
