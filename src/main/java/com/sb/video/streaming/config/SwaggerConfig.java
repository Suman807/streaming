package com.sb.video.streaming.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class SwaggerConfig {
    private static final String BEARER_AUTH = "bearerAuth";
    private static final String REFRESH_COOKIE_AUTH = "refreshCookieAuth";

    @Bean
    public OpenAPI customOpenAPI(@Value("${jwt.RefreshTokenCookieName}") String refreshCookieName) {
        return new OpenAPI()
                .info(new Info()
                        .title("Video Streaming API")
                        .version("1.0")
                        .description("Manage accounts, upload and retrieve videos, and administer users and their content.")
                )
                .tags(List.of(
                        new Tag().name("Home APIs").description("Registration, sign-in, sign-out, and token management"),
                        new Tag().name("User APIs").description("Account and video management for the signed-in user"),
                        new Tag().name("Video APIs").description("Video upload, listing, and deletion"),
                        new Tag().name("Admin APIs").description("Administrative video and user endpoints")
                ))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Use the access token returned by login or token renewal."))
                        .addSecuritySchemes(REFRESH_COOKIE_AUTH, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.COOKIE)
                                .name(refreshCookieName)
                                .description("Use the refresh token cookie set by login or token renewal.")));
    }

    @Bean
    public OpenApiCustomizer documentAuthentication() {
        return openApi -> {
            Paths paths = openApi.getPaths();
            if (paths == null) {
                return;
            }

            List<SecurityRequirement> refreshCookieOnly = List.of(new SecurityRequirement().addList(REFRESH_COOKIE_AUTH));
            setOperationSecurity(paths, "/register", PathItem.HttpMethod.POST, List.of());
            setOperationSecurity(paths, "/login", PathItem.HttpMethod.POST, List.of());
            setOperationSecurity(paths, "/refresh", PathItem.HttpMethod.POST, refreshCookieOnly);
            setOperationSecurity(paths, "/refresh", PathItem.HttpMethod.DELETE, refreshCookieOnly);
        };
    }

    private void setOperationSecurity(Paths paths, String path, PathItem.HttpMethod method,
                                      List<SecurityRequirement> security) {
        PathItem pathItem = paths.get(path);
        if (pathItem == null) {
            return;
        }
        Operation operation = pathItem.readOperationsMap().get(method);
        if (operation != null) {
            operation.setSecurity(security);
        }
    }
}
