package com.fintech.recon.service;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.ResultSet;
import com.datastax.oss.driver.api.core.cql.Row;
import com.fintech.recon.dto.ReconciliationReport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Service for reconciling Postgres ledger with Cassandra projections
 */
@Service
public class ReconciliationService {

    private static final Logger logger = LoggerFactory.getLogger(ReconciliationService.class);

    private final JdbcTemplate jdbcTemplate;
    private final CqlSession cassandraSession;

    public ReconciliationService(JdbcTemplate jdbcTemplate, CqlSession cassandraSession) {
        this.jdbcTemplate = jdbcTemplate;
        this.cassandraSession = cassandraSession;
    }

    public ReconciliationReport reconcile(Instant from, Instant to) {
        logger.info("Starting reconciliation for period: {} to {}", from, to);

        ReconciliationReport report = new ReconciliationReport();
        report.setTimeRange(from + " to " + to);

        // Get transaction IDs from Postgres
        String postgresSql = "SELECT transaction_id FROM transactions WHERE created_at >= ? AND created_at <= ?";
        List<String> postgresTransactionIds = jdbcTemplate.queryForList(
                postgresSql, String.class, from, to);
        
        report.setPostgresCount(postgresTransactionIds.size());
        logger.info("Found {} transactions in Postgres", postgresTransactionIds.size());

        // Get transaction IDs from Cassandra
        // Note: This is a simplified query - in production you'd need to query by partition
        Set<String> cassandraTransactionIds = new HashSet<>();
        try {
            String cassandraCql = "SELECT transaction_id FROM fintech.account_activity_by_day " +
                    "WHERE occurred_at >= ? AND occurred_at <= ? ALLOW FILTERING";
            ResultSet rs = cassandraSession.execute(cassandraCql, from, to);
            
            for (Row row : rs) {
                cassandraTransactionIds.add(row.getString("transaction_id"));
            }
            
            report.setCassandraCount(cassandraTransactionIds.size());
            logger.info("Found {} transactions in Cassandra", cassandraTransactionIds.size());
        } catch (Exception e) {
            logger.warn("Error querying Cassandra: {}. Continuing with partial reconciliation.", 
                    e.getMessage());
            report.setCassandraCount(0);
        }

        // Find missing transactions in Cassandra
        List<String> missingInCassandra = new ArrayList<>();
        for (String txId : postgresTransactionIds) {
            if (!cassandraTransactionIds.contains(txId)) {
                missingInCassandra.add(txId);
            }
        }

        report.setMissingInCassandra(missingInCassandra.size());
        report.setMissingTransactionIds(missingInCassandra.subList(
                0, Math.min(10, missingInCassandra.size()))); // Only first 10

        // Check DLQ count (messages that failed)
        // In a real implementation, you'd query Kafka for DLQ message count
        report.setDlqCount(0); // Placeholder

        // Determine status
        if (missingInCassandra.isEmpty()) {
            report.setStatus("CLEAN");
        } else if (missingInCassandra.size() < postgresTransactionIds.size() * 0.01) {
            report.setStatus("WARNING");
        } else {
            report.setStatus("CRITICAL");
        }

        logger.info("Reconciliation complete. Status: {}, Missing: {}", 
                report.getStatus(), report.getMissingInCassandra());

        return report;
    }
}
