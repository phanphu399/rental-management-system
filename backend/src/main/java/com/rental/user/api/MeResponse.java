package com.rental.user.api;

import com.rental.user.domain.Role;

/** Public identity of the authenticated user (GET /users/me). */
public record MeResponse(Long id, String email, String fullName, Role role) {
}
