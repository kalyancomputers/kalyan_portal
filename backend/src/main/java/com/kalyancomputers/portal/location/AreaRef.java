package com.kalyancomputers.portal.location;

import jakarta.validation.constraints.NotNull;

/** Points to one division, sub division or taluka, and so to everything under it. */
public record AreaRef(@NotNull AreaLevel level, @NotNull Long id) {
}
