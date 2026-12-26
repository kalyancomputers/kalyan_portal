package com.kalyancomputers.portal.project;

/** In the order in which a project goes through them. */
public enum Stage {
    DATE_ALLOTTED("Date allotted", false),
    SURVEY("Survey", true),
    SOFT_COPY("Soft copy submitted", true),
    HARD_COPY("Hard copy submitted", true),
    TS_ORDER("TS order uploaded", false),
    DTP_SUBMITTED("DTP submitted", false),
    DTP_ORDER("DTP order", false);

    private final String label;
    private final boolean forEngineer;

    Stage(String label, boolean forEngineer) {
        this.label = label;
        this.forEngineer = forEngineer;
    }

    String label() {
        return label;
    }

    /** The admin submits all stages, the engineer only these. */
    boolean isForEngineer() {
        return forEngineer;
    }

    /** Allotment needs an engineer and the two orders need their PDFs, so a date alone is not enough for them. */
    boolean needsOnlyADate() {
        return this != DATE_ALLOTTED && this != TS_ORDER && this != DTP_ORDER;
    }
}
