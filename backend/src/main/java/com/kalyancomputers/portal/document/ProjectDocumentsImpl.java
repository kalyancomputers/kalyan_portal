package com.kalyancomputers.portal.document;

import com.kalyancomputers.portal.common.audit.AuditEvent;
import com.kalyancomputers.portal.common.audit.AuditService;
import com.kalyancomputers.portal.common.security.CurrentUser;
import com.kalyancomputers.portal.project.ProjectDocuments;
import com.kalyancomputers.portal.project.ProjectRef;
import com.kalyancomputers.portal.project.Stage;
import java.time.Clock;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
class ProjectDocumentsImpl implements ProjectDocuments {

    private static final Logger log = LoggerFactory.getLogger(ProjectDocumentsImpl.class);

    private final DocumentRepository documents;
    private final AuditService audit;
    private final Clock clock;

    ProjectDocumentsImpl(DocumentRepository documents, AuditService audit, Clock clock) {
        this.documents = documents;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void markReplaced(ProjectRef project, Set<Stage> stages, CurrentUser admin) {
        documents.findByProjectIdOrderById(project.id()).stream()
                .filter(document -> !document.isReplaced() && stages.contains(document.getKind().stage()))
                .forEach(document -> {
                    document.markReplaced(clock.instant());
                    String detail = project.code() + " " + document.getKind() + " " + document.getName();
                    audit.record(AuditEvent.DOCUMENT_REPLACED, admin.id(), "DOCUMENT", document.getId(), detail);
                    log.info("{} id={} {}", AuditEvent.DOCUMENT_REPLACED, document.getId(), detail);
                });
    }

    @Override
    public boolean exist(Long projectId) {
        return documents.existsByProjectId(projectId);
    }

    @Override
    public Set<Long> findProjectsWithDocuments() {
        return documents.findProjectIds();
    }
}
