package com.runtimerangers.incident.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class CurrentUser {
    private Jwt getAuthenticatedJwt(){
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null ||
                !authentication.isAuthenticated() ||
                !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new IllegalStateException("Authenticated JWT not found");
        }

        return jwt;
    }

    public Long getUserId() {
        Object userId = getAuthenticatedJwt().getClaim("userId");

        if (!(userId instanceof Number number)) {
            throw new IllegalStateException("Invalid user ID in JWT");
        }

        return number.longValue();
    }

    public String getRole() {
        return getAuthenticatedJwt().getClaimAsString("role");
    }
}

