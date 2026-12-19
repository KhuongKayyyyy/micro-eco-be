package com.example.apiGateway.security;

import java.util.List;

/**
 * Decides which role a request needs. Pure functions so the rules are easy to unit test.
 */
public final class AccessPolicy {

    public enum Access { PUBLIC, GUEST_OK, USER, ADMIN }

    public static final String ROLE_USER = "USER";
    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_GUEST = "GUEST";

    /** Catalog prefixes: GET is public, any write needs ADMIN. */
    private static final List<String> CATALOG_PREFIXES = List.of(
            "/api/v1/products", "/api/v1/brands", "/brand", "/product-categories", "/articles");

    private AccessPolicy() {
    }

    /** Swagger UI, its static assets and the proxied per-service OpenAPI documents. */
    public static boolean isDocs(String path) {
        return path.equals("/swagger-ui.html") || matches(path, "/swagger-ui")
                || matches(path, "/webjars") || matches(path, "/v3/api-docs");
    }

    public static boolean isInternal(String path) {
        return path.equals("/internal") || path.startsWith("/internal/");
    }

    /**
     * Rejects paths that downstream servers could normalise into a different (more privileged) path,
     * e.g. {@code /api/v1/products/../admin/users}.
     */
    public static boolean isSuspicious(String rawPath) {
        String p = rawPath.toLowerCase();
        return p.contains("..") || p.contains("//") || p.contains(";") || p.contains("\\")
                || p.contains("%2e") || p.contains("%2f") || p.contains("%5c") || p.contains("%00");
    }

    public static Access resolve(String method, String path) {
        if ("OPTIONS".equalsIgnoreCase(method)) {
            return Access.PUBLIC;
        }
        if (isDocs(path) && ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method))) {
            return Access.PUBLIC;
        }
        if (matches(path, "/api/v1/auth")) {
            return Access.PUBLIC;
        }
        if (matches(path, "/api/v1/admin")) {
            return Access.ADMIN;
        }
        boolean read = "GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method);
        if (CATALOG_PREFIXES.stream().anyMatch(prefix -> matches(path, prefix))) {
            return read ? Access.PUBLIC : Access.ADMIN;
        }
        if (read && matches(path, "/api/v1/search")) {
            return Access.PUBLIC;
        }
        if (matches(path, "/api/v1/cart") || matches(path, "/api/v1/guest-cart")) {
            return path.endsWith("/merge-to-user") || path.endsWith("/merge-from-guest")
                    ? Access.USER : Access.GUEST_OK;
        }
        return Access.USER;
    }

    public static boolean permits(Access required, String role) {
        if (required == Access.PUBLIC) {
            return true;
        }
        if (role == null) {
            return false;
        }
        return switch (required) {
            case ADMIN -> ROLE_ADMIN.equals(role);
            case USER -> ROLE_USER.equals(role) || ROLE_ADMIN.equals(role);
            case GUEST_OK -> ROLE_USER.equals(role) || ROLE_ADMIN.equals(role) || ROLE_GUEST.equals(role);
            case PUBLIC -> true;
        };
    }

    private static boolean matches(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }
}
