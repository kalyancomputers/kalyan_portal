package com.kalyancomputers.portal.location;

public record NamedArea(AreaLevel level, Long id, String label) {

    static NamedArea of(AreaLevel level, Long id, String name) {
        return new NamedArea(level, id, name + " " + level.label());
    }

    public AreaRef ref() {
        return new AreaRef(level, id);
    }
}
