package com.kalyancomputers.portal.project;

/** What the document lists show about a project. Officers see it too, so it holds no names, dates or delays. */
public record ProjectSummary(Long id, String code, String name, String division, String subDivision, String taluka,
        ProjectStatus status, boolean archived) {
}
