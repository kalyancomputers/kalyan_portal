package com.kalyancomputers.portal.common.security;

import java.util.List;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

public class PortalAuthentication extends AbstractAuthenticationToken {

    static final String PASSWORD_CHANGE_REQUIRED = "PASSWORD_CHANGE_REQUIRED";

    private final transient CurrentUser user;

    public PortalAuthentication(CurrentUser user) {
        super(authorities(user));
        this.user = user;
        setAuthenticated(true);
    }

    /** With a temporary password the user gets no role, so everything that needs a role is closed. */
    private static List<GrantedAuthority> authorities(CurrentUser user) {
        return List.of(new SimpleGrantedAuthority(
                user.mustChangePassword() ? PASSWORD_CHANGE_REQUIRED : "ROLE_" + user.role().name()));
    }

    @Override
    public CurrentUser getPrincipal() {
        return user;
    }

    @Override
    public Object getCredentials() {
        return null;
    }

    @Override
    public String getName() {
        return user.username();
    }
}
