CREATE TABLE transaction (
    id UUID PRIMARY KEY,
    idempotency_key VARCHAR(255) UNIQUE NOT NULL,
    description TEXT NOT NULL,
    effective_date DATE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    metadata JSONB
);

CREATE INDEX idx_transaction_effective_date ON transaction(effective_date);

CREATE TABLE transaction_entry (
    id UUID PRIMARY KEY,
    transaction_id UUID NOT NULL REFERENCES transaction(id) ON DELETE CASCADE,
    account_id UUID NOT NULL REFERENCES account(id),
    direction VARCHAR(10) NOT NULL,
    amount DECIMAL(19, 4) NOT NULL CHECK (amount > 0),
    currency VARCHAR(3) NOT NULL
);

CREATE INDEX idx_transaction_entry_transaction_id ON transaction_entry(transaction_id);
CREATE INDEX idx_transaction_entry_account_id ON transaction_entry(account_id);