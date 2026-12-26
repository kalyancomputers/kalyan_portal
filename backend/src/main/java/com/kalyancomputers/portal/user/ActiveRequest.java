package com.kalyancomputers.portal.user;

import jakarta.validation.constraints.NotNull;

record ActiveRequest(@NotNull Boolean active) {
}
