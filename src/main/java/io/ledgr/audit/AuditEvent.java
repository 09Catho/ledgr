package io.ledgr.audit;

import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Type;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_event")
public class AuditEvent {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String action;

    @Column(name = "entity_id", nullable = false)
    private UUID entityId;

    @Column(name = "entity_type", nullable = false)
    private String entityType;

    @Column(name = "performed_by", nullable = false)
    private String performedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Type(JsonType.class)
    @Column(name = "request_body", columnDefinition = "jsonb")
    private Object requestBody;

    protected AuditEvent() {}

    public AuditEvent(UUID id, String action, UUID entityId, String entityType, String performedBy, Instant createdAt, Object requestBody) {
        this.id = id;
        this.action = action;
        this.entityId = entityId;
        this.entityType = entityType;
        this.performedBy = performedBy;
        this.createdAt = createdAt;
        this.requestBody = requestBody;
    }

    public UUID getId() {
        return id;
    }

    public String getAction() {
        return action;
    }

    public UUID getEntityId() {
        return entityId;
    }

    public String getEntityType() {
        return entityType;
    }

    public String getPerformedBy() {
        return performedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Object getRequestBody() {
        return requestBody;
    }
}