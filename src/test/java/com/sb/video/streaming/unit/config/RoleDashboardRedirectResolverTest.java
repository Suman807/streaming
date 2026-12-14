package com.sb.video.streaming.unit.config;

import com.sb.video.streaming.model.Role;
import com.sb.video.streaming.config.RoleDashboardRedirectResolver;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RoleDashboardRedirectResolverTest {

    @Test
    void mapsEachRoleToTheConfiguredFrontend() {
        RoleDashboardRedirectResolver resolver = new RoleDashboardRedirectResolver("http://localhost:5174");

        assertEquals("http://localhost:5174/admin", resolver.redirectTo(Role.ADMIN));
        assertEquals("http://localhost:5174/user", resolver.redirectTo(Role.USER));
    }

    @Test
    void removesTrailingSlashesFromFrontendUrl() {
        RoleDashboardRedirectResolver resolver = new RoleDashboardRedirectResolver("http://localhost:5174///");

        assertEquals("http://localhost:5174/admin", resolver.redirectTo(Role.ADMIN));
    }
}
