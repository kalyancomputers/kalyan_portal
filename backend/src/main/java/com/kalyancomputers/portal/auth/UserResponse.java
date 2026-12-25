package com.kalyancomputers.portal.auth;

import com.kalyancomputers.portal.common.security.CurrentUser;
import com.kalyancomputers.portal.user.Role;
import com.kalyancomputers.portal.user.User;

record UserResponse(Long id, String username, String fullName, Role role, boolean mustChangePassword) {

    static UserResponse of(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getFullName(), user.getRole(),
                user.isMustChangePassword());
    }

    static UserResponse of(CurrentUser user) {
        return new UserResponse(user.id(), user.username(), user.fullName(), user.role(), user.mustChangePassword());
    }
}
