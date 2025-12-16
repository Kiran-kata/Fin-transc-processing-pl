package com.fintech.recon.dto;

import java.util.List;

/**
 * Reconciliation report DTO
 */
public class ReconciliationReport {

    private String timeRange;
    private long postgresCount;
    private long cassandraCount;
    private long missingInCassandra;
    private long mismatchedRecords;
    private long dlqCount;
    private List<String> missingTransactionIds;
    private String status;

    // Getters and Setters
    public String getTimeRange() {
        return timeRange;
    }

    public void setTimeRange(String timeRange) {
        this.timeRange = timeRange;
    }

    public long getPostgresCount() {
        return postgresCount;
    }

    public void setPostgresCount(long postgresCount) {
        this.postgresCount = postgresCount;
    }

    public long getCassandraCount() {
        return cassandraCount;
    }

    public void setCassandraCount(long cassandraCount) {
        this.cassandraCount = cassandraCount;
    }

    public long getMissingInCassandra() {
        return missingInCassandra;
    }

    public void setMissingInCassandra(long missingInCassandra) {
        this.missingInCassandra = missingInCassandra;
    }

    public long getMismatchedRecords() {
        return mismatchedRecords;
    }

    public void setMismatchedRecords(long mismatchedRecords) {
        this.mismatchedRecords = mismatchedRecords;
    }

    public long getDlqCount() {
        return dlqCount;
    }

    public void setDlqCount(long dlqCount) {
        this.dlqCount = dlqCount;
    }

    public List<String> getMissingTransactionIds() {
        return missingTransactionIds;
    }

    public void setMissingTransactionIds(List<String> missingTransactionIds) {
        this.missingTransactionIds = missingTransactionIds;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
