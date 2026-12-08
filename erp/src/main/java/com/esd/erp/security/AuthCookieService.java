package com.esd.erp.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletResponse;

@Component
public class AuthCookieService {

    public static final String ACCESS_COOKIE = "access_token";
    public static final String REFRESH_COOKIE = "refresh_token";

    @Value("${app.cookie.secure:false}") private boolean secure;
    @Value("${app.cookie.same-site:Lax}") private String sameSite;
    @Value("${jwt.expiration-seconds}") private long accessSeconds;
    @Value("${jwt.refresh-expiration-seconds}") private long refreshSeconds;

    public void addAuthCookies(HttpServletResponse res, String access, String refresh) {
        res.addHeader(HttpHeaders.SET_COOKIE, build(ACCESS_COOKIE, access, "/", accessSeconds).toString());
        // refresh cookie is only sent to the auth endpoints
        res.addHeader(HttpHeaders.SET_COOKIE, build(REFRESH_COOKIE, refresh, "/api/auth", refreshSeconds).toString());
    }

    public void clear(HttpServletResponse res) {
        res.addHeader(HttpHeaders.SET_COOKIE, build(ACCESS_COOKIE, "", "/", 0).toString());
        res.addHeader(HttpHeaders.SET_COOKIE, build(REFRESH_COOKIE, "", "/api/auth", 0).toString());
    }

    private ResponseCookie build(String name, String value, String path, long maxAge) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite(sameSite)
                .path(path)
                .maxAge(maxAge)
                .build();
    }
}
