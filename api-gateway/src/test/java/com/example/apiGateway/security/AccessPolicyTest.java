package com.example.apiGateway.security;

import com.example.apiGateway.security.AccessPolicy.Access;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccessPolicyTest {

    @Test
    void swaggerPathsArePublicForReadsOnly() {
        assertEquals(Access.PUBLIC, AccessPolicy.resolve("GET", "/swagger-ui.html"));
        assertEquals(Access.PUBLIC, AccessPolicy.resolve("GET", "/swagger-ui/index.html"));
        assertEquals(Access.PUBLIC, AccessPolicy.resolve("GET", "/webjars/swagger-ui/index.css"));
        assertEquals(Access.PUBLIC, AccessPolicy.resolve("GET", "/v3/api-docs/user"));
        assertEquals(Access.PUBLIC, AccessPolicy.resolve("GET", "/v3/api-docs/swagger-config"));
        assertEquals(Access.USER, AccessPolicy.resolve("POST", "/v3/api-docs/user"));
        assertTrue(AccessPolicy.isInternal("/internal/v1/inventory/skus/batch"));
    }

    @Test
    void catalogReadsArePublicButWritesNeedAdmin() {
        assertEquals(Access.PUBLIC, AccessPolicy.resolve("GET", "/api/v1/products/123/detail"));
        assertEquals(Access.PUBLIC, AccessPolicy.resolve("GET", "/api/v1/products/123/reviews"));
        assertEquals(Access.PUBLIC, AccessPolicy.resolve("GET", "/brand"));
        assertEquals(Access.PUBLIC, AccessPolicy.resolve("GET", "/api/v1/search/products"));
        assertEquals(Access.ADMIN, AccessPolicy.resolve("POST", "/api/v1/products"));
        assertEquals(Access.ADMIN, AccessPolicy.resolve("DELETE", "/articles/1"));
    }

    @Test
    void authIsPublicAdminNeedsAdminCartAllowsGuest() {
        assertEquals(Access.PUBLIC, AccessPolicy.resolve("POST", "/api/v1/auth/login"));
        assertEquals(Access.PUBLIC, AccessPolicy.resolve("POST", "/api/v1/auth/guest-token"));
        assertEquals(Access.ADMIN, AccessPolicy.resolve("GET", "/api/v1/admin/orders"));
        assertEquals(Access.GUEST_OK, AccessPolicy.resolve("POST", "/api/v1/cart/items"));
        assertEquals(Access.GUEST_OK, AccessPolicy.resolve("POST", "/api/v1/guest-cart/items"));
        assertEquals(Access.USER, AccessPolicy.resolve("POST", "/api/v1/guest-cart/merge-to-user"));
        assertEquals(Access.USER, AccessPolicy.resolve("POST", "/api/v1/orders/checkout"));
        assertEquals(Access.USER, AccessPolicy.resolve("GET", "/api/v1/users/me"));
    }

    @Test
    void rolesAreChecked() {
        assertTrue(AccessPolicy.permits(Access.USER, "ADMIN"));
        assertTrue(AccessPolicy.permits(Access.GUEST_OK, "GUEST"));
        assertFalse(AccessPolicy.permits(Access.USER, "GUEST"));
        assertFalse(AccessPolicy.permits(Access.ADMIN, "USER"));
        assertFalse(AccessPolicy.permits(Access.USER, null));
    }

    @Test
    void internalAndTraversalPathsAreBlocked() {
        assertTrue(AccessPolicy.isInternal("/internal/v1/products/batch-ids"));
        assertFalse(AccessPolicy.isInternal("/api/v1/products"));
        assertTrue(AccessPolicy.isSuspicious("/api/v1/products/../admin/users"));
        assertTrue(AccessPolicy.isSuspicious("/api/v1/products/%2e%2e/admin"));
        assertFalse(AccessPolicy.isSuspicious("/api/v1/products/abc-123/detail"));
    }
}
