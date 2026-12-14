package com.sb.video.streaming.services;

import jakarta.servlet.http.HttpServletResponse;

public interface CookieService {
    //create method to attach cookie in response
    void attachRefreshCookie(HttpServletResponse response, String value, int maxAge);

    //method to clear cookie from response
    void clearRefreshCookie(HttpServletResponse response);

    // Prevent caching of responses carrying auth tokens or cookie updates
    void addNoStoreHeaders(HttpServletResponse response);
}
