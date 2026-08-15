package com.rental.security;

import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import com.rental.common.error.ErrorResponse;
import com.rental.common.error.ErrorResponseWriter;
import com.rental.common.error.RequestIdFilter;

/**
 * Phase 0 placeholder: authentication is not implemented yet, so all requests
 * are permitted and sessions are stateless. Replaced by JWT-based security in Phase 1.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final ErrorResponseWriter errorResponseWriter;

    public SecurityConfig(ErrorResponseWriter errorResponseWriter) {
        this.errorResponseWriter = errorResponseWriter;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) ->
                                errorResponseWriter.write(response, HttpStatus.UNAUTHORIZED,
                                        errorBody(request, "UNAUTHORIZED", "Authentication required")))
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                errorResponseWriter.write(response, HttpStatus.FORBIDDEN,
                                        errorBody(request, "ACCESS_DENIED", "Access denied"))));
        return http.build();
    }

    private ErrorResponse errorBody(HttpServletRequest request, String code, String message) {
        Object requestId = request.getAttribute(RequestIdFilter.ATTRIBUTE);
        return new ErrorResponse(requestId != null ? requestId.toString() : "", code, message, List.of());
    }
}
