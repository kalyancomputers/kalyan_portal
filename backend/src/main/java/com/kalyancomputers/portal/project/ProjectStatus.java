package com.kalyancomputers.portal.project;

public enum ProjectStatus {
    PENDING, ALLOTTED, STARTED, COMPLETED, TS_UPLOADED, DTP_SUBMITTED, DTP_ORDER;

    static ProjectStatus afterStages(int submitted) {
        return switch (submitted) {
            case 0 -> PENDING;
            case 1 -> ALLOTTED;
            case 2, 3 -> STARTED;
            case 4 -> COMPLETED;
            case 5 -> TS_UPLOADED;
            case 6 -> DTP_SUBMITTED;
            default -> DTP_ORDER;
        };
    }
}
