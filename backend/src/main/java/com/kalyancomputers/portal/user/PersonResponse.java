package com.kalyancomputers.portal.user;

import com.kalyancomputers.portal.location.NamedArea;
import java.util.List;

record PersonResponse(Long id, String username, String fullName, String designation, String email, String phone,
        boolean active, boolean mustChangePassword, List<NamedArea> areas) {

    static PersonResponse of(User user, List<NamedArea> areas) {
        return new PersonResponse(user.getId(), user.getUsername(), user.getFullName(), user.getDesignation(),
                user.getEmail(), user.getPhone(), user.isEnabled(), user.isMustChangePassword(), areas);
    }
}
