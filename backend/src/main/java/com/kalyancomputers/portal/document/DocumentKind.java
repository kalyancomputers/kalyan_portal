package com.kalyancomputers.portal.document;

import com.kalyancomputers.portal.project.Stage;
import java.util.Set;

/** The category of a document. It alone decides who may see the document. */
enum DocumentKind {
    /** Belong to a stage: a project has at most one current document of each. */
    ALLOTMENT_ORDER(Audience.PROJECT_PEOPLE, Stage.DATE_ALLOTTED),
    TS_ORDER(Audience.PROJECT_PEOPLE, Stage.TS_ORDER),
    DTP_ORDER(Audience.PROJECT_PEOPLE, Stage.DTP_ORDER),
    /** Added by the admin on the Documents screen. */
    BILL(Audience.ADMIN_ONLY, null),
    DRAWING(Audience.ADMIN_ONLY, null),
    REPORT(Audience.ADMIN_ONLY, null),
    OTHER(Audience.ADMIN_ONLY, null);

    private enum Audience {
        ADMIN_ONLY,
        /** Also the engineer of the project and the officers of its area. */
        PROJECT_PEOPLE
    }

    private final Audience audience;
    private final Stage stage;

    DocumentKind(Audience audience, Stage stage) {
        this.audience = audience;
        this.stage = stage;
    }

    boolean isForAdminOnly() {
        return audience == Audience.ADMIN_ONLY;
    }

    /** The others are uploaded together with their stage and are never deleted. */
    boolean isAddedOnDocumentsScreen() {
        return stage == null;
    }

    /** Empty for documents added on the Documents screen. */
    Stage stage() {
        return stage;
    }

    /** When the project is moved back and this stage is removed, the document is marked as replaced. */
    boolean belongsToOneOf(Set<Stage> stages) {
        return stage != null && stages.contains(stage);
    }
}
