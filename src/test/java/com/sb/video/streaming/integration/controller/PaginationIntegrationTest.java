package com.sb.video.streaming.integration.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.sb.video.streaming.model.Role;
import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.Video;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = "jwt.RefreshTokenCookieName=streamingTestRefresh")
class PaginationIntegrationTest extends IntegrationTestSupport {
    @Test
    void ownVideosKeepArrayCompatibilityAndPagePastADeletedCursorThroughUndatedUploads() throws Exception {
        User owner = createUser(Role.USER);
        User other = createUser(Role.USER);
        LocalDate today = LocalDate.of(2026, 1, 2);
        List<String> sameDay = List.of(upload(owner, today), upload(owner, today)).stream()
                .map(video -> video.getId().toString()).sorted(Comparator.reverseOrder()).toList();
        Video older = upload(owner, today.minusDays(1));
        List<String> undated = List.of(upload(owner, null), upload(owner, null)).stream()
                .map(video -> video.getId().toString()).sorted(Comparator.reverseOrder()).toList();
        upload(other, today);
        String access = accessToken(owner);

        JsonNode legacy = json(mvc.perform(authorized("/api/v1/videos", access))
                .andExpect(status().isOk()).andReturn());
        assertTrue(legacy.isArray());
        assertEquals(5, legacy.size());

        JsonNode first = page("/api/v1/videos", access, "1", null);
        assertEquals(List.of(sameDay.getFirst()), ids(first));
        videos.deleteById(UUID.fromString(sameDay.getFirst()));

        JsonNode second = page("/api/v1/videos", access, "2", token(first));
        assertEquals(List.of(sameDay.getLast(), older.getId().toString()), ids(second));
        JsonNode third = page("/api/v1/videos", access, "1", token(second));
        assertEquals(List.of(undated.getFirst()), ids(third));
        JsonNode last = page("/api/v1/videos", access, null, token(third));
        assertEquals(List.of(undated.getLast()), ids(last));
        assertTrue(last.required("nextPageToken").isNull());

        JsonNode empty = page("/api/v1/videos", accessToken(createUser(Role.USER)), "100", null);
        assertEquals(List.of(), ids(empty));
        assertTrue(empty.required("nextPageToken").isNull());
    }

    @Test
    void adminListsUseDatabaseScopesAndExcludeTheSignedInAdmin() throws Exception {
        User admin = createUser(Role.ADMIN);
        User owner = createUser(Role.USER);
        User other = createUser(Role.USER);
        Video older = upload(owner, LocalDate.of(2026, 1, 1));
        Video newest = upload(owner, LocalDate.of(2026, 1, 3));
        Video otherUpload = upload(other, LocalDate.of(2026, 1, 2));
        String access = accessToken(admin);

        JsonNode all = page("/admin", access, "1", null);
        assertEquals(List.of(newest.getId().toString()), ids(all));
        assertEquals(List.of(otherUpload.getId().toString(), older.getId().toString()),
                ids(page("/admin", access, null, token(all))));

        String path = "/admin/users/" + owner.getId() + "/videos";
        JsonNode own = page(path, access, "1", null);
        assertEquals(List.of(newest.getId().toString()), ids(own));
        JsonNode last = page(path, access, "1", token(own));
        assertEquals(List.of(older.getId().toString()), ids(last));
        assertTrue(last.required("nextPageToken").isNull());

        JsonNode firstUser = page("/admin/users", access, "1", null);
        JsonNode lastUser = page("/admin/users", access, "1", token(firstUser));
        List<String> expected = List.of(owner.getId().toString(), other.getId().toString()).stream().sorted().toList();
        assertEquals(List.of(expected.getFirst()), ids(firstUser));
        assertEquals(List.of(expected.getLast()), ids(lastUser));
        assertTrue(lastUser.required("nextPageToken").isNull());
    }

    @Test
    void invalidPageInputsAndTokensFromAnotherRouteCallerOrTargetAreRejected() throws Exception {
        User admin = createUser(Role.ADMIN);
        User secondAdmin = createUser(Role.ADMIN);
        User owner = createUser(Role.USER);
        upload(owner, null);
        upload(owner, null);
        String adminAccess = accessToken(admin);
        String ownerPath = "/admin/users/" + owner.getId() + "/videos";
        String next = token(page(ownerPath, adminAccess, "1", null));

        for (String badSize : List.of("", "0", "-1", "101", "abc")) {
            mvc.perform(authorized(ownerPath, adminAccess).param("pageSize", badSize))
                    .andExpect(status().isBadRequest());
        }
        for (String badToken : List.of("", "not-a-token", "a".repeat(257))) {
            mvc.perform(authorized(ownerPath, adminAccess).param("pageToken", badToken))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(authorized("/admin", adminAccess).param("pageToken", next))
                .andExpect(status().isBadRequest());
        mvc.perform(authorized("/admin/users/" + secondAdmin.getId() + "/videos", adminAccess)
                        .param("pageToken", next))
                .andExpect(status().isBadRequest());
        mvc.perform(authorized(ownerPath, accessToken(secondAdmin)).param("pageToken", next))
                .andExpect(status().isBadRequest());
        mvc.perform(authorized(ownerPath, accessToken(owner)).param("pageSize", "1"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/videos").param("pageSize", "1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void swaggerDocumentsPaginationParametersAndBothResponseShapes() throws Exception {
        JsonNode paths = json(mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn())
                .required("paths");
        for (String route : List.of("/api/v1/videos", "/admin", "/admin/users", "/admin/users/{userId}/videos")) {
            JsonNode operation = paths.required(route).required("get");
            List<String> parameters = new ArrayList<>();
            operation.required("parameters").forEach(parameter -> parameters.add(parameter.required("name").asText()));
            assertTrue(parameters.containsAll(List.of("pageSize", "pageToken")), route);
            JsonNode schemas = operation.at("/responses/200/content/application~1json/schema/oneOf");
            assertEquals(2, schemas.size(), route);
            assertEquals("array", schemas.get(0).required("type").asText(), route);
            String pageType = route.equals("/admin/users") ? "UserPage" : "VideoPage";
            assertEquals("#/components/schemas/" + pageType, schemas.get(1).required("$ref").asText(), route);
        }
    }

    @Test
    void swaggerDocumentsTheRunningServerApiGroupsAndAuthentication() throws Exception {
        JsonNode spec = json(mvc.perform(get("http://localhost:8081/v3/api-docs"))
                .andExpect(status().isOk()).andReturn());
        assertEquals("http://localhost:8081", spec.at("/servers/0/url").asText());

        Set<String> tags = new HashSet<>();
        spec.required("tags").forEach(tag -> tags.add(tag.required("name").asText()));
        assertEquals(Set.of("Home APIs", "User APIs", "Video APIs", "Admin APIs"), tags);

        JsonNode schemes = spec.at("/components/securitySchemes");
        JsonNode bearer = schemes.required("bearerAuth");
        assertEquals("http", bearer.required("type").asText());
        assertEquals("bearer", bearer.required("scheme").asText());
        assertEquals("JWT", bearer.required("bearerFormat").asText());
        assertEquals(objectMapper.readTree("[{\"bearerAuth\":[]}]"), spec.required("security"));

        JsonNode cookie = schemes.required("refreshCookieAuth");
        assertEquals("apiKey", cookie.required("type").asText());
        assertEquals("cookie", cookie.required("in").asText());
        assertEquals("streamingTestRefresh", cookie.required("name").asText());

        JsonNode paths = spec.required("paths");
        JsonNode noSecurity = objectMapper.createArrayNode();
        assertEquals(noSecurity, paths.required("/register").required("post").required("security"));
        assertEquals(noSecurity, paths.required("/login").required("post").required("security"));
        assertFalse(paths.required("/logout").required("post").has("security"));
        assertFalse(paths.required("/admin").required("get").has("security"));
        assertFalse(paths.required("/api/v1/videos").required("get").has("security"));

        JsonNode refresh = paths.required("/refresh");
        JsonNode cookieOnly = objectMapper.readTree("[{\"refreshCookieAuth\":[]}]");
        assertEquals(cookieOnly, refresh.required("post").required("security"));
        assertEquals(cookieOnly, refresh.required("delete").required("security"));
        JsonNode cleanupResponses = refresh.at("/delete/responses");
        assertTrue(cleanupResponses.has("401"));
        assertTrue(cleanupResponses.has("500"));
        assertEquals("Successfully deleted expired and revoked refresh tokens",
                cleanupResponses.at("/200/content/text~1plain/examples/cleanupStarted/value").asText());
    }

    private Video upload(User owner, LocalDate date) {
        return videos.saveAndFlush(Video.builder().user(owner).title("Test upload").uploadDate(date).build());
    }

    private JsonNode page(String path, String access, String size, String token) throws Exception {
        MockHttpServletRequestBuilder request = authorized(path, access);
        if (size != null) {
            request.param("pageSize", size);
        }
        if (token != null) {
            request.param("pageToken", token);
        }
        return json(mvc.perform(request).andExpect(status().isOk()).andReturn());
    }

    private MockHttpServletRequestBuilder authorized(String path, String access) {
        return get(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + access);
    }

    private List<String> ids(JsonNode page) {
        List<String> ids = new ArrayList<>();
        page.required("items").forEach(item -> ids.add(item.required("id").asText()));
        return ids;
    }

    private String token(JsonNode page) {
        JsonNode token = page.required("nextPageToken");
        assertTrue(token.isTextual());
        return token.asText();
    }
}
