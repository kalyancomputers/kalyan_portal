package com.kalyancomputers.portal.location;

public enum AreaLevel {
    DIVISION("division"),
    SUB_DIVISION("sub division"),
    TALUKA("taluka");

    private final String label;

    AreaLevel(String label) {
        this.label = label;
    }

    String label() {
        return label;
    }
}
