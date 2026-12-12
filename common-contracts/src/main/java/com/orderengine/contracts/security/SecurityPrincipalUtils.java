package com.orderengine.contracts.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

public final class SecurityPrincipalUtils {

    private SecurityPrincipalUtils() {}

    public static String currentSubject() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            throw new AccessDeniedException("Missing authenticated JWT principal");
        }
        return jwt.getSubject();
    }

    public static boolean hasRole(String role) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }
        String target = role.startsWith("ROLE_") ? role : "ROLE_" + role;
        return auth.getAuthorities().stream()
                .anyMatch(a -> target.equals(a.getAuthority()));
    }

    public static void assertOwnerOrAdmin(String resourceOwnerId) {
        if (hasRole("ROLE_ADMIN") || hasRole("ROLE_SERVICE")) {
            return;
        }
        String subject = currentSubject();
        if (resourceOwnerId == null || !resourceOwnerId.equals(subject)) {
            throw new AccessDeniedException("Principal is not authorized to access this resource");
        }
    }
}