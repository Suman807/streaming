package com.sb.video.streaming.unit.services;

import com.sb.video.streaming.services.impl.CookieServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CookieServiceTest {
    @Test
    void attachesConfiguredRefreshCookie() {
        CookieServiceImpl service = new CookieServiceImpl("refreshToken", true, true, ".example.com", "Lax");
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.attachRefreshCookie(response, "token-value", 3600);

        String cookie = response.getHeader(HttpHeaders.SET_COOKIE);
        assertTrue(cookie.contains("refreshToken=token-value"));
        assertTrue(cookie.contains("Max-Age=3600"));
        assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("Secure"));
        assertTrue(cookie.contains("Domain=.example.com"));
        assertTrue(cookie.contains("SameSite=Lax"));
        assertTrue(cookie.contains("Path=/"));
    }

    @Test
    void clearsCookieWithMatchingScopeAndZeroAge() {
        CookieServiceImpl service = new CookieServiceImpl("refreshToken", true, true, ".example.com", "Lax");
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.clearRefreshCookie(response);

        String cookie = response.getHeader(HttpHeaders.SET_COOKIE);
        assertTrue(cookie.contains("refreshToken="));
        assertTrue(cookie.contains("Max-Age=0"));
        assertTrue(cookie.contains("Domain=.example.com"));
        assertTrue(cookie.contains("Path=/"));
    }

    @Test
    void blankDomainIsOmittedAndNoStoreHeadersAreSet() {
        CookieServiceImpl service = new CookieServiceImpl("refreshToken", true, false, "", "Strict");
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.attachRefreshCookie(response, "value", 10);
        service.addNoStoreHeaders(response);

        assertFalse(response.getHeader(HttpHeaders.SET_COOKIE).contains("Domain="));
        assertFalse(response.getHeader(HttpHeaders.SET_COOKIE).contains("Secure"));
        assertEquals("no-store", response.getHeader(HttpHeaders.CACHE_CONTROL));
        assertEquals("no-cache", response.getHeader("Pragma"));
    }
}
