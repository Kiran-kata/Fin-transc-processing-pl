package com.fintech.ledger.service;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.PreparedStatement;
import com.fintech.common.event.TransactionEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Service for writing to Cassandra projections
 */
@Service
@ConditionalOnProperty(name = "cassandra.enabled", havingValue = "true", matchIfMissing = true)
public class CassandraProjectionService {

    private static final Logger logger = LoggerFactory.getLogger(CassandraProjectionService.class);

    private final CqlSession session;
    private PreparedStatement insertActivityStatement;

    public CassandraProjectionService(CqlSession session) {
        this.session = session;
        prepareStatements();
    }

    private void prepareStatements() {
        try {
            // Prepare insert statement for account_activity_by_day
            String insertCql = "INSERT INTO fintech.account_activity_by_day " +
                    "(account_id, day, occurred_at, transaction_id, amount, type, status) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?)";
            insertActivityStatement = session.prepare(insertCql);
            logger.info("Cassandra prepared statements ready");
        } catch (Exception e) {
            logger.error("Failed to prepare Cassandra statements: {}", e.getMessage(), e);
        }
    }

    public void writeAccountActivity(TransactionEvent event, String transactionId) {
        try {
            LocalDate day = LocalDate.ofInstant(event.getOccurredAt(), ZoneOffset.UTC);

            session.execute(insertActivityStatement.bind(
                    event.getAccountId(),
                    day,
                    event.getOccurredAt(),
                    transactionId,
                    event.getAmount(),
                    event.getType().name(),
                    "POSTED"
            ));

            logger.debug("Wrote account activity to Cassandra for account: {}, day: {}", 
                    event.getAccountId(), day);
        } catch (Exception e) {
            logger.error("Failed to write to Cassandra: {}", e.getMessage(), e);
            throw e;
        }
    }
}
