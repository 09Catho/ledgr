CREATE TABLE audit_event (
    id UUID PRIMARY KEY,
    action VARCHAR(255) NOT NULL,
    entity_id UUID NOT NULL,
    entity_type VARCHAR(255) NOT NULL,
    performed_by VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    request_body JSONB
);

CREATE INDEX idx_audit_event_entity_id ON audit_event(entity_id);
CREATE INDEX idx_audit_event_created_at ON audit_event(created_at);