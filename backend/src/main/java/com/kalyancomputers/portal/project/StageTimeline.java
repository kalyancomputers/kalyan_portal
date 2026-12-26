package com.kalyancomputers.portal.project;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** How many days a stage may take, counted from the stage before. */
@Entity
@Table(name = "stage_timelines")
class StageTimeline {

    @Id
    @Enumerated(EnumType.STRING)
    private Stage stage;
    private int expectedDays;

    protected StageTimeline() {
    }

    void setExpectedDays(int expectedDays) {
        this.expectedDays = expectedDays;
    }

    Stage getStage() {
        return stage;
    }

    int getExpectedDays() {
        return expectedDays;
    }
}
