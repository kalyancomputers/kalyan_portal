package com.kalyancomputers.portal.document;

import com.kalyancomputers.portal.project.ProjectSummary;

record DocumentWithProject(DocumentResponse document, ProjectSummary project) {
}
