package com.kalyancomputers.portal.project;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

/** A submitted stage. */
@Entity
@Table(name = "project_stages")
class ProjectStage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long projectId;
    @Enumerated(EnumType.STRING)
    private Stage stage;
    private LocalDate doneOn;
    private Long submittedBy;
    private Instant submittedAt;

    protected ProjectStage() {
    }

    ProjectStage(Long projectId, Stage stage, LocalDate doneOn, Long submittedBy, Instant submittedAt) {
        this.projectId = projectId;
        this.stage = stage;
        this.doneOn = doneOn;
        this.submittedBy = submittedBy;
        this.submittedAt = submittedAt;
    }

    void correctDate(LocalDate newDoneOn) {
        this.doneOn = newDoneOn;
    }

    Long getProjectId() {
        return projectId;
    }

    Stage getStage() {
        return stage;
    }

    LocalDate getDoneOn() {
        return doneOn;
    }
}
