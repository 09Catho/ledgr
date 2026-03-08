package io.ledgr.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.UUID;

@Repository
public interface AuditRepository extends JpaRepository<AuditEvent, UUID> {
    Page<AuditEvent> findByEntityIdAndCreatedAtBetween(UUID entityId, Instant from, Instant to, Pageable pageable);
}