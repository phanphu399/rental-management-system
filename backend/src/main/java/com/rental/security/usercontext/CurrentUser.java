package com.rental.security.usercontext;

import com.rental.user.domain.Role;

/**
 * Authenticated identity for the current request. Always derived from
 * {@link org.springframework.security.core.context.SecurityContextHolder},
 * never from client-supplied IDs.
 */
public record CurrentUser(Long id, Role role) {
}
