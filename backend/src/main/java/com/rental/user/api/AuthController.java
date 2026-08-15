package com.rental.user.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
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
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final RefreshCookieManager refreshCookieManager;

    public AuthController(AuthService authService, RefreshCookieManager refreshCookieManager) {
        this.authService = authService;
        this.refreshCookieManager = refreshCookieManager;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        AuthSession session = authService.login(request);
        addCookie(response, refreshCookieManager.createCookie(session.refreshToken()));
        return toResponse(session);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(HttpServletRequest request, HttpServletResponse response) {
        String rawToken = refreshCookieManager.readCookie(request);
        if (rawToken == null) {
            throw new InvalidRefreshTokenException();
        }
        AuthSession session;
        try {
            session = authService.refresh(rawToken);
        } catch (InvalidRefreshTokenException e) {
            addCookie(response, refreshCookieManager.clearCookie());
            throw e;
        }
        addCookie(response, refreshCookieManager.createCookie(session.refreshToken()));
        return toResponse(session);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        String rawToken = refreshCookieManager.readCookie(request);
        if (rawToken != null) {
            authService.logout(rawToken);
        }
        addCookie(response, refreshCookieManager.clearCookie());
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(HttpServletRequest request) {
        CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        return new CsrfResponse(token != null ? token.getToken() : "");
    }

    private void addCookie(HttpServletResponse response, ResponseCookie cookie) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private AuthResponse toResponse(AuthSession session) {
        return new AuthResponse(session.accessToken(), session.tokenType(),
                session.expiresInSeconds(), session.user());
    }
}
