package com.kalyancomputers.portal.project;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "projects")
class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String code;
    private String name;
    private Long talukaId;
    /** Set together with the stage DATE_ALLOTTED, and empty until then. */
    private Long engineerId;
    private boolean archived;

    protected Project() {
    }

    Project(String code, String name, Long talukaId) {
        this.code = code;
        this.name = name;
        this.talukaId = talukaId;
    }

    void changeDetails(String newName, Long newTalukaId) {
        this.name = newName;
        this.talukaId = newTalukaId;
    }

    void assignEngineer(Long newEngineerId) {
        this.engineerId = newEngineerId;
    }

    void setArchived(boolean archived) {
        this.archived = archived;
    }

    Long getId() {
        return id;
    }

    String getCode() {
        return code;
    }

    String getName() {
        return name;
    }

    Long getTalukaId() {
        return talukaId;
    }

    Long getEngineerId() {
        return engineerId;
    }

    boolean isArchived() {
        return archived;
    }
}
