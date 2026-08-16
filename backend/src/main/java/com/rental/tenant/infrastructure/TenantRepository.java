package com.rental.tenant.infrastructure;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import com.rental.tenant.domain.Tenant;

/** Ownership-scoped access only — no unscoped finders are exposed. */
public interface TenantRepository extends JpaRepository<Tenant, Long> {

    Page<Tenant> findByCreatedBy(Long createdBy, Pageable pageable);

    Optional<Tenant> findByIdAndCreatedBy(Long id, Long createdBy);

    Optional<Tenant> findByIdAndUserId(Long id, Long userId);

    /**
     * Internal 1:1 user-account -> tenant resolution (Phase 7 maintenance and
     * notification recipient lookup). Not exposed through any read API; the
     * tenant is always validated against the caller's ownership elsewhere.
     */
    Optional<Tenant> findByUserId(Long userId);

    long countByUserId(Long userId);
}
