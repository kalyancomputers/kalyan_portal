package com.kalyancomputers.portal.document;

import static java.util.function.Function.identity;
import static java.util.stream.Collectors.toMap;

import com.kalyancomputers.portal.common.audit.AuditEvent;
import com.kalyancomputers.portal.common.audit.AuditService;
import com.kalyancomputers.portal.common.exception.ApiException;
import com.kalyancomputers.portal.common.logging.LogText;
import com.kalyancomputers.portal.common.security.CurrentUser;
import com.kalyancomputers.portal.common.storage.FileStorage;
import com.kalyancomputers.portal.common.storage.StorageException;
import com.kalyancomputers.portal.project.ProjectDocuments;
import com.kalyancomputers.portal.project.ProjectRef;
import com.kalyancomputers.portal.project.ProjectService;
import com.kalyancomputers.portal.project.ProjectSummary;
import com.kalyancomputers.portal.project.Stage;
import com.kalyancomputers.portal.user.Role;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * The admin sees everything. Others see a document only when it is current, its kind is not for the admin only, and
 * they may see the documents of its project: an engineer of own projects, an officer of own areas.
 * A temporary link opens a current document of any kind, as long as its project is not archived.
 * An upload is checked first, then sent to the storage, then saved. The database is not kept waiting for the storage.
 */
@Service
class DocumentService implements SharedDocuments {

    record Pdf(String fileName, byte[] content) {
    }

    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);
    private static final String PDF_ENDING = ".pdf";
    private static final int MAX_FILE_NAME = 255;

    private final DocumentRepository documents;
    private final ProjectService projects;
    private final ProjectDocuments projectDocuments;
    private final FileStorage storage;
    private final TransactionTemplate transaction;
    private final AuditService audit;
    private final Clock clock;

    DocumentService(DocumentRepository documents, ProjectService projects, ProjectDocuments projectDocuments,
            FileStorage storage, TransactionTemplate transaction, AuditService audit, Clock clock) {
        this.documents = documents;
        this.projects = projects;
        this.projectDocuments = projectDocuments;
        this.storage = storage;
        this.transaction = transaction;
        this.audit = audit;
        this.clock = clock;
    }

    /** The newest first. */
    List<DocumentWithProject> findAll(CurrentUser user) {
        Map<Long, ProjectSummary> visible = projects.findAllForDocuments(user).stream()
                .collect(toMap(ProjectSummary::id, identity()));
        return documents.findAllByOrderByIdDesc().stream()
                .filter(document -> visible.containsKey(document.getProjectId()) && maySee(document, user))
                .map(document -> new DocumentWithProject(DocumentResponse.of(document),
                        visible.get(document.getProjectId())))
                .toList();
    }

    DocumentWithProject findOne(Long id, CurrentUser user) {
        Document document = find(id, user);
        return new DocumentWithProject(DocumentResponse.of(document),
                projects.findForDocuments(document.getProjectId(), user).orElseThrow(DocumentService::notFound));
    }

    List<DocumentResponse> findByProject(Long projectId, CurrentUser user) {
        projects.findForDocuments(projectId, user).orElseThrow(DocumentService::notFound);
        return documents.findByProjectIdOrderById(projectId).stream()
                .filter(document -> maySee(document, user)).map(DocumentResponse::of).toList();
    }

    Pdf read(Long id, CurrentUser user) {
        Document document = find(id, user);
        byte[] content = storage.read(document.getStorageId());
        log.info("DOCUMENT_VIEWED id={} project={}", id, document.getProjectId());
        return new Pdf(document.getFileName(), content);
    }

    @Override
    public SharedDocument checkMayBeShared(Long id, CurrentUser admin) {
        Document document = find(id, admin);
        if (!document.isCurrent()) {
            throw new ApiException(HttpStatus.CONFLICT, "NOT_CURRENT",
                    "This document is replaced or deleted and cannot be shared.");
        }
        return describe(document, projects.checkNotArchived(document.getProjectId(), admin));
    }

    @Override
    public Optional<SharedDocument> findShared(Long id) {
        return documents.findById(id).filter(Document::isCurrent)
                .flatMap(document -> projects.findNotArchived(document.getProjectId())
                        .map(project -> describe(document, project)));
    }

    @Override
    public Optional<byte[]> readShared(Long id) {
        return findShared(id).flatMap(shared -> documents.findById(id))
                .map(document -> storage.read(document.getStorageId()));
    }

    private static SharedDocument describe(Document document, ProjectRef project) {
        String number = document.getOrderNumber();
        return new SharedDocument(document.getId(), document.getName() + (number == null ? "" : " " + number),
                document.getFileName(), project.code());
    }

    void add(NewDocumentRequest request, CurrentUser admin) {
        if (!request.kind().isAddedOnDocumentsScreen()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "WRONG_CATEGORY",
                    "Allotment, TS and DTP orders are uploaded with their project.");
        }
        PdfCheck.check(request.file());
        ProjectRef project = projects.checkNotArchived(request.projectId(), admin);
        upload(project, request.name(), request.file(), storageId -> {
            projects.checkNotArchived(project.id(), admin);
            save(project, request.kind(), request.name(), null, request.file(), storageId, admin);
        });
    }

    /** The PDF stays in the storage, and the admin can still see it. */
    void remove(Long id, CurrentUser admin) {
        transaction.executeWithoutResult(status -> {
            Long projectId = find(id, admin).getProjectId();
            ProjectRef project = projects.checkNotArchived(projectId, admin);
            // Read again after the project is locked, so that it is not removed twice
            Document document = find(id, admin);
            if (!document.getKind().isAddedOnDocumentsScreen()) {
                throw new ApiException(HttpStatus.CONFLICT, "NEVER_DELETED",
                        "Allotment, TS and DTP orders cannot be deleted.");
            }
            if (!document.isCurrent()) {
                throw new ApiException(HttpStatus.CONFLICT, "ALREADY_REMOVED",
                        "This document is already deleted. Reload the page.");
            }
            document.markRemoved(clock.instant());
            documents.save(document);
            String detail = project.code() + " " + document.getKind() + " " + document.getName();
            audit.record(AuditEvent.DOCUMENT_REMOVED, admin.id(), "DOCUMENT", id, detail);
            log.info("{} id={} {}", AuditEvent.DOCUMENT_REMOVED, id, detail);
        });
    }

    /** The PDF that was there before is kept and marked as replaced. */
    void addAllotmentOrder(Long projectId, AllotmentOrderRequest request, CurrentUser admin) {
        PdfCheck.check(request.file());
        ProjectRef project = projects.checkAllotted(projectId, admin);
        upload(project, request.name(), request.file(), storageId -> {
            // Again, because the project can have changed during the upload
            projects.checkAllotted(projectId, admin);
            projectDocuments.markReplaced(project, Set.of(Stage.DATE_ALLOTTED), admin);
            save(project, DocumentKind.ALLOTMENT_ORDER, request.name(), null, request.file(), storageId, admin);
        });
    }

    /** Submits the stage of a TS or DTP order together with its PDF. */
    void submitOrder(Long projectId, DocumentKind kind, OrderRequest request, CurrentUser admin) {
        PdfCheck.check(request.file());
        ProjectRef project = projects.checkOrder(projectId, kind.stage(), request.date(), admin);
        upload(project, request.name(), request.file(), storageId -> {
            projects.submitOrder(projectId, kind.stage(), request.date(), admin);
            save(project, kind, request.name(), request.number(), request.file(), storageId, admin);
        });
    }

    private void upload(ProjectRef project, String name, MultipartFile file, Consumer<String> saving) {
        String fileName = name.toLowerCase(Locale.ROOT).endsWith(PDF_ENDING) ? name : name + PDF_ENDING;
        String storageId = storage.save(project.code(), fileName, file.getResource());
        try {
            transaction.executeWithoutResult(status -> saving.accept(storageId));
        } catch (RuntimeException e) {
            removeUnused(storageId);
            throw e;
        }
    }

    private void removeUnused(String storageId) {
        try {
            storage.delete(storageId);
        } catch (StorageException e) {
            log.warn("An unused upload stays in the storage: {}", storageId);
        }
    }

    private void save(ProjectRef project, DocumentKind kind, String name, String orderNumber, MultipartFile file,
            String storageId, CurrentUser admin) {
        Document document = documents.save(new Document(project.id(), kind, name, orderNumber, fileNameOf(file),
                file.getSize(), storageId, admin.id(), clock.instant()));
        String detail = "%s %s %s%s, file %s, %d bytes".formatted(project.code(), kind, name,
                orderNumber == null ? "" : " " + orderNumber, document.getFileName(), file.getSize());
        audit.record(AuditEvent.DOCUMENT_UPLOADED, admin.id(), "DOCUMENT", document.getId(), detail);
        log.info("{} id={} {}", AuditEvent.DOCUMENT_UPLOADED, document.getId(), detail);
    }

    /** Without a path, and short enough for the database. */
    private static String fileNameOf(MultipartFile file) {
        String name = LogText.clean(file.getOriginalFilename());
        name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1).strip();
        return name.isEmpty() ? "document.pdf" : name.substring(Math.max(0, name.length() - MAX_FILE_NAME));
    }

    private Document find(Long id, CurrentUser user) {
        return documents.findById(id)
                .filter(found -> maySee(found, user)
                        && projects.findForDocuments(found.getProjectId(), user).isPresent())
                .orElseThrow(DocumentService::notFound);
    }

    /** Together with the check of its project, this decides every access to a document. */
    private static boolean maySee(Document document, CurrentUser user) {
        return user.role() == Role.ADMIN || (document.isCurrent() && !document.getKind().isForAdminOnly());
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND",
                "This document does not exist or you may not see it.");
    }
}
