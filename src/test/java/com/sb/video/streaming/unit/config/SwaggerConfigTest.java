package com.sb.video.streaming.unit.config;

import com.sb.video.streaming.config.SwaggerConfig;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SwaggerConfigTest {
    private final SwaggerConfig config = new SwaggerConfig();

    @Test
    void appliesAuthenticationOverridesToTheMatchingOperations() {
        Operation publicLogin = new Operation();
        Operation registration = new Operation();
        Operation renew = new Operation();
        Operation cleanup = new Operation();
        Operation logout = new Operation();
        OpenAPI api = config.customOpenAPI("refreshCookie")
                .path("/login", new PathItem().post(publicLogin))
                .path("/register", new PathItem().post(registration))
                .path("/refresh", new PathItem().post(renew).delete(cleanup))
                .path("/logout", new PathItem().post(logout));

        config.documentAuthentication().customise(api);

        assertEquals(List.of(), publicLogin.getSecurity());
        assertEquals(List.of(), registration.getSecurity());
        List<SecurityRequirement> cookieOnly = List.of(new SecurityRequirement().addList("refreshCookieAuth"));
        assertEquals(cookieOnly, renew.getSecurity());
        assertEquals(cookieOnly, cleanup.getSecurity());
        assertNull(logout.getSecurity());
    }

    @Test
    void leavesRoutesAndMethodsOutsideTheSpecAbsent() {
        OpenAPI empty = new OpenAPI();
        OpenAPI filtered = new OpenAPI().path("/refresh", new PathItem().post(new Operation()));

        config.documentAuthentication().customise(empty);
        config.documentAuthentication().customise(filtered);

        assertNull(empty.getPaths());
        assertEquals(1, filtered.getPaths().size());
        assertNull(filtered.getPaths().get("/refresh").getDelete());
    }
}
