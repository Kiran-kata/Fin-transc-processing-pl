-- Cassandra Schema for Financial Transaction Projections
-- Query-optimized views for fast read access

-- Create keyspace (run once)
-- NOTE: For production, use NetworkTopologyStrategy with appropriate replication
CREATE KEYSPACE IF NOT EXISTS fintech 
WITH replication = {
    'class': 'SimpleStrategy',
    'replication_factor': 1
};

USE fintech;

-- Account activity by day table
-- Optimized for querying recent account activity
-- Partition key: (account_id, day) - keeps data for same account/day together
-- Clustering key: occurred_at DESC - newest transactions first
CREATE TABLE IF NOT EXISTS account_activity_by_day (
    account_id TEXT,
    day DATE,
    occurred_at TIMESTAMP,
    transaction_id TEXT,
    amount TEXT,
    type TEXT,
    status TEXT,
    PRIMARY KEY ((account_id, day), occurred_at)
) WITH CLUSTERING ORDER BY (occurred_at DESC)
  AND comment = 'Account activity timeline partitioned by account and day'
  AND compaction = {
    'class': 'TimeWindowCompactionStrategy',
    'compaction_window_size': 1,
    'compaction_window_unit': 'DAYS'
  };

-- Additional indexes if needed for other query patterns
-- CREATE INDEX IF NOT EXISTS idx_activity_status ON account_activity_by_day(status);

-- Query examples:
-- 1. Get recent activity for an account
-- SELECT * FROM account_activity_by_day 
-- WHERE account_id = 'ACC-9001' 
-- AND day = '2025-12-15' 
-- LIMIT 100;

-- 2. Get activity for date range (requires multiple queries, one per day)
-- SELECT * FROM account_activity_by_day 
-- WHERE account_id = 'ACC-9001' 
-- AND day IN ('2025-12-15', '2025-12-14', '2025-12-13');

-- Alternative table: Customer transaction summary
-- Useful for customer-level aggregations
CREATE TABLE IF NOT EXISTS customer_transaction_summary (
    customer_id TEXT,
    month TEXT,
    transaction_count COUNTER,
    PRIMARY KEY (customer_id, month)
) WITH comment = 'Monthly transaction count per customer';

-- Alternative table: Transaction by ID (for direct lookups)
CREATE TABLE IF NOT EXISTS transactions_by_id (
    transaction_id TEXT PRIMARY KEY,
    account_id TEXT,
    customer_id TEXT,
    type TEXT,
    amount TEXT,
    currency TEXT,
    status TEXT,
    occurred_at TIMESTAMP
) WITH comment = 'Transaction lookup by ID';

-- Production considerations:
-- 1. Replication: Use NetworkTopologyStrategy with RF >= 3
-- 2. Consistency: Use QUORUM for reads/writes (balance of consistency and availability)
-- 3. TTL: Consider adding TTL for old data archival
-- 4. Compaction: Use TimeWindowCompactionStrategy for time-series data
-- 5. Compression: Enable compression for storage efficiency

-- Example with production settings:
-- CREATE TABLE account_activity_by_day (
--     ...
-- ) WITH CLUSTERING ORDER BY (occurred_at DESC)
--   AND gc_grace_seconds = 864000
--   AND compaction = {
--     'class': 'TimeWindowCompactionStrategy',
--     'compaction_window_size': 1,
--     'compaction_window_unit': 'DAYS'
--   }
--   AND compression = {
--     'class': 'LZ4Compressor'
--   }
--   AND default_time_to_live = 7776000;  -- 90 days
