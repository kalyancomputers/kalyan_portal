package com.kalyancomputers.portal.project;

import com.kalyancomputers.portal.common.security.CurrentUser;
import java.util.Set;

/** What a project needs from the document module, which implements this. */
public interface ProjectDocuments {

    /** Marks the current PDFs of these stages as replaced. They are kept, but only the admin sees them. */
    void markReplaced(ProjectRef project, Set<Stage> stages, CurrentUser admin);

    /** Also counts replaced ones. */
    boolean exist(Long projectId);

    Set<Long> findProjectsWithDocuments();
}
