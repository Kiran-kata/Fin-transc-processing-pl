-- PostgreSQL Schema for Financial Transaction Ledger
-- Source of truth for all financial transactions

-- Transactions table
-- Stores the main transaction records with idempotency key
CREATE TABLE IF NOT EXISTS transactions (
    transaction_id UUID PRIMARY KEY,
    idempotency_key VARCHAR(255) NOT NULL UNIQUE,
    account_id VARCHAR(100) NOT NULL,
    customer_id VARCHAR(100) NOT NULL,
    type VARCHAR(20) NOT NULL CHECK (type IN ('DEBIT', 'CREDIT', 'TRANSFER')),
    amount NUMERIC(18, 2) NOT NULL CHECK (amount > 0),
    currency VARCHAR(3) NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('POSTED', 'REJECTED', 'PENDING')),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- Indexes for transactions table
CREATE INDEX IF NOT EXISTS idx_transactions_idempotency_key ON transactions(idempotency_key);
CREATE INDEX IF NOT EXISTS idx_transactions_account_id ON transactions(account_id);
CREATE INDEX IF NOT EXISTS idx_transactions_customer_id ON transactions(customer_id);
CREATE INDEX IF NOT EXISTS idx_transactions_created_at ON transactions(created_at);
CREATE INDEX IF NOT EXISTS idx_transactions_status ON transactions(status);

-- Ledger entries table
-- Double-entry bookkeeping ledger
CREATE TABLE IF NOT EXISTS ledger_entries (
    entry_id UUID PRIMARY KEY,
    transaction_id UUID NOT NULL REFERENCES transactions(transaction_id),
    account_id VARCHAR(100) NOT NULL,
    direction VARCHAR(10) NOT NULL CHECK (direction IN ('DEBIT', 'CREDIT')),
    amount NUMERIC(18, 2) NOT NULL CHECK (amount > 0),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- Indexes for ledger_entries table
CREATE INDEX IF NOT EXISTS idx_ledger_entries_transaction_id ON ledger_entries(transaction_id);
CREATE INDEX IF NOT EXISTS idx_ledger_entries_account_id ON ledger_entries(account_id);
CREATE INDEX IF NOT EXISTS idx_ledger_entries_created_at ON ledger_entries(created_at);

-- Processed events table
-- Tracks which events have been processed (for idempotency)
CREATE TABLE IF NOT EXISTS processed_events (
    event_id UUID PRIMARY KEY,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    checksum VARCHAR(64)
);

-- Index for processed_events table
CREATE INDEX IF NOT EXISTS idx_processed_events_processed_at ON processed_events(processed_at);

-- Comments for documentation
COMMENT ON TABLE transactions IS 'Main transaction records with idempotency guarantees';
COMMENT ON COLUMN transactions.idempotency_key IS 'Client-provided key for idempotent processing';
COMMENT ON COLUMN transactions.amount IS 'Transaction amount with 2 decimal precision';
COMMENT ON COLUMN transactions.status IS 'Current status: POSTED (successful), REJECTED, or PENDING';

COMMENT ON TABLE ledger_entries IS 'Double-entry ledger entries for each transaction';
COMMENT ON COLUMN ledger_entries.direction IS 'DEBIT (reduces balance) or CREDIT (increases balance)';

COMMENT ON TABLE processed_events IS 'Tracks processed Kafka event IDs to prevent duplicate processing';
