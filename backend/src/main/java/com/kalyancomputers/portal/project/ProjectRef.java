package com.kalyancomputers.portal.project;

/** What other modules need to know about a project. */
public record ProjectRef(Long id, String code) {

    static ProjectRef of(Project project) {
        return new ProjectRef(project.getId(), project.getCode());
    }
}
