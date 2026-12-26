package com.kalyancomputers.portal.document;

import com.kalyancomputers.portal.project.Stage;

/** A project has at most one current document of each kind. */
enum DocumentKind {
    ALLOTMENT_ORDER(Stage.DATE_ALLOTTED),
    TS_ORDER(Stage.TS_ORDER);

    private final Stage stage;

    DocumentKind(Stage stage) {
        this.stage = stage;
    }

    /** When the project is moved back and this stage is removed, the document is marked as replaced. */
    Stage stage() {
        return stage;
    }
}
