package com.rental.security.usercontext;

import java.io.IOException;
import java.util.List;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import com.rental.security.jwt.JwtService;
import com.rental.user.domain.User;
import com.rental.user.infrastructure.UserRepository;

/**
 * Authenticates a request from its Bearer access token. The role and account
 * status are always re-read from the database, never trusted from the token
 * payload, so disabled accounts are rejected immediately. Invalid tokens leave
 * the request unauthenticated (the 401 entry point responds).
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String AUTHORIZATION_HEADER = "Authorization";
    public static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(JwtService jwtService, UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader(AUTHORIZATION_HEADER);
        if (StringUtils.hasText(header) && header.startsWith(BEARER_PREFIX)) {
            JwtService.ParsedAccessToken parsed = jwtService.parseAccessToken(header.substring(BEARER_PREFIX.length()));
            if (parsed != null) {
                authenticate(parsed.userId());
            }
        }
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove("userId");
            MDC.remove("role");
        }
    }

    private void authenticate(Long userId) {
        userRepository.findById(userId)
                .filter(User::isActive)
                .ifPresent(user -> {
                    CurrentUser currentUser = new CurrentUser(user.getId(), user.getRole());
                    var authentication = new UsernamePasswordAuthenticationToken(
                            currentUser, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                    MDC.put("userId", String.valueOf(user.getId()));
                    MDC.put("role", user.getRole().name());
                });
    }
}
