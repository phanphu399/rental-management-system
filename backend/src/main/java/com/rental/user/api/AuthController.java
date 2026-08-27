package com.rental.user.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.rental.common.error.InvalidRefreshTokenException;
import com.rental.security.refresh.RefreshCookieManager;
import com.rental.user.application.AuthService;
import com.rental.user.application.AuthSession;

/**
 * Authentication endpoints (Design B). The refresh token is only ever carried
 * in an HttpOnly cookie; it never appears in the request or response body.
 * Each user gets a dedicated cookie (refresh_token_{userId}) to support
 * multi-account login from the same browser.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final String USER_ID_HEADER = "X-User-Id";

    private final AuthService authService;
    private final RefreshCookieManager refreshCookieManager;

    public AuthController(AuthService authService, RefreshCookieManager refreshCookieManager) {
        this.authService = authService;
        this.refreshCookieManager = refreshCookieManager;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        AuthSession session = authService.login(request);
        Long userId = session.user().id();
        addCookie(response, refreshCookieManager.createCookie(session.refreshToken(), userId));
        return toResponse(session);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(HttpServletRequest request, HttpServletResponse response) {
        Long userId = extractUserId(request);
        String rawToken = refreshCookieManager.readCookie(request, userId);
        if (rawToken == null) {
            throw new InvalidRefreshTokenException();
        }
        AuthSession session;
        try {
            session = authService.refresh(rawToken);
        } catch (InvalidRefreshTokenException e) {
            addCookie(response, refreshCookieManager.clearCookie(userId));
            throw e;
        }
        // Prefer the identity bound to the rotated token over the client X-User-Id
        // header so a stale/forged header cannot pin the cookie to the wrong user.
        Long sessionUserId = session.user().id();
        addCookie(response, refreshCookieManager.createCookie(session.refreshToken(), sessionUserId));
        return toResponse(session);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        Long userId = extractUserId(request);
        String rawToken = refreshCookieManager.readCookie(request, userId);
        Optional<Long> resolvedUserId = rawToken != null ? authService.logout(rawToken) : Optional.empty();
        Long cookieUser = resolvedUserId.orElse(userId);
        if (cookieUser != null) {
            addCookie(response, refreshCookieManager.clearCookie(cookieUser));
        }
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(HttpServletRequest request) {
        CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        return new CsrfResponse(token != null ? token.getToken() : "");
    }

    private Long extractUserId(HttpServletRequest request) {
        String header = request.getHeader(USER_ID_HEADER);
        if (header != null) {
            try {
                return Long.parseLong(header);
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }

    private void addCookie(HttpServletResponse response, ResponseCookie cookie) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private AuthResponse toResponse(AuthSession session) {
        return new AuthResponse(session.accessToken(), session.tokenType(),
                session.expiresInSeconds(), session.user());
    }
}
