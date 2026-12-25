package com.kalyancomputers.portal.common.security;

import com.kalyancomputers.portal.user.Role;

/** The logged in user. Inject with @AuthenticationPrincipal. */
public record CurrentUser(Long id, String username, String fullName, Role role, boolean mustChangePassword) {
}
