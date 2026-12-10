CREATE TABLE IF NOT EXISTS payments (
 id UUID PRIMARY KEY,
 reference VARCHAR(120) NOT NULL,
 idempotency_key VARCHAR(120) NOT NULL UNIQUE,
 amount NUMERIC(19,2) NOT NULL CHECK (amount > 0),
 currency CHAR(3) NOT NULL,
 status VARCHAR(24) NOT NULL,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS ix_payments_reference ON payments(reference);
