package com.sb.video.streaming.config;

import com.sb.video.streaming.model.Role;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class RoleDashboardRedirectResolver {

    private final String frontendUrl;

    public RoleDashboardRedirectResolver(@Value("${frontend.url}") String frontendUrl) {
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    public String redirectTo(Role role) {
        return frontendUrl + switch (role) {
            case ADMIN -> "/admin";
            case USER -> "/user";
        };
    }
}
