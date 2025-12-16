package com.fintech.ledger.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fintech.common.event.DlqEnvelope;
import com.fintech.common.event.FailureClassification;
import com.fintech.common.event.TransactionEvent;
import com.fintech.ledger.entity.LedgerEntry;
import com.fintech.ledger.entity.ProcessedEvent;
import com.fintech.ledger.entity.Transaction;
import com.fintech.ledger.repository.LedgerEntryRepository;
import com.fintech.ledger.repository.ProcessedEventRepository;
import com.fintech.ledger.repository.TransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class LedgerService {

    private static final Logger logger = LoggerFactory.getLogger(LedgerService.class);

    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final CassandraProjectionService cassandraService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${spring.application.name}")
    private String serviceName;

    @Value("${topics.transactionsDlq}")
    private String dlqTopic;

    public LedgerService(TransactionRepository transactionRepository,
                        LedgerEntryRepository ledgerEntryRepository,
                        ProcessedEventRepository processedEventRepository,
                        @Autowired(required = false) CassandraProjectionService cassandraService,
                        KafkaTemplate<String, String> kafkaTemplate,
                        ObjectMapper objectMapper) {
        this.transactionRepository = transactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.processedEventRepository = processedEventRepository;
        this.cassandraService = cassandraService;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void processTransaction(TransactionEvent event) throws Exception {
        logger.info("Processing transaction event: {} with idempotencyKey: {}",
                event.getEventId(), event.getIdempotencyKey());

        // Check idempotency - has this been processed before?
        Optional<Transaction> existing = transactionRepository.findByIdempotencyKey(event.getIdempotencyKey());
        if (existing.isPresent()) {
            logger.info("Idempotent hit for idempotencyKey: {}. Transaction already exists: {}",
                    event.getIdempotencyKey(), existing.get().getTransactionId());
            return; // Already processed, skip
        }

        // Create transaction record
        String transactionId = UUID.randomUUID().toString();
        Transaction transaction = new Transaction();
        transaction.setTransactionId(transactionId);
        transaction.setIdempotencyKey(event.getIdempotencyKey());
        transaction.setAccountId(event.getAccountId());
        transaction.setCustomerId(event.getCustomerId());
        transaction.setType(Transaction.TransactionTypeEntity.valueOf(event.getType().name()));
        transaction.setAmount(event.getAmountDecimal());
        transaction.setCurrency(event.getCurrency());
        transaction.setStatus(Transaction.TransactionStatusEntity.POSTED);
        transaction.setCreatedAt(Instant.now());

        transactionRepository.save(transaction);

        // Create ledger entry
        LedgerEntry entry = new LedgerEntry();
        entry.setEntryId(UUID.randomUUID().toString());
        entry.setTransactionId(transactionId);
        entry.setAccountId(event.getAccountId());
        entry.setDirection(mapTypeToDirection(event.getType().name()));
        entry.setAmount(event.getAmountDecimal());
        entry.setCreatedAt(Instant.now());

        ledgerEntryRepository.save(entry);

        // Mark event as processed
        ProcessedEvent processedEvent = new ProcessedEvent();
        processedEvent.setEventId(event.getEventId());
        processedEvent.setProcessedAt(Instant.now());
        processedEventRepository.save(processedEvent);

        logger.info("Successfully posted transaction {} to Postgres ledger", transactionId);

        // Write to Cassandra projection (if enabled)
        if (cassandraService != null) {
            try {
                cassandraService.writeAccountActivity(event, transactionId);
                logger.info("Successfully wrote transaction {} to Cassandra projection", transactionId);
            } catch (Exception e) {
                logger.error("Failed to write to Cassandra, but Postgres committed. TransactionId: {}", 
                        transactionId, e);
                // In production, you might want to handle this more carefully
                // For now, we let Postgres be the source of truth and Cassandra is eventual
            }
        } else {
            logger.debug("Cassandra disabled, skipping projection write");
        }
    }

    public void sendToDlq(TransactionEvent event, String errorMessage, 
                         FailureClassification classification, int retryCount) {
        try {
            DlqEnvelope dlqEnvelope = new DlqEnvelope();
            dlqEnvelope.setService(serviceName);
            dlqEnvelope.setTopic("transactions.incoming");
            dlqEnvelope.setClassification(classification);
            dlqEnvelope.setErrorMessage(errorMessage);
            dlqEnvelope.setRetryCount(retryCount);
            dlqEnvelope.setOriginalEvent(event);

            String dlqJson = objectMapper.writeValueAsString(dlqEnvelope);
            kafkaTemplate.send(dlqTopic, event.getAccountId(), dlqJson);

            logger.info("Sent event {} to DLQ after {} retries. Classification: {}", 
                    event.getEventId(), retryCount, classification);
        } catch (Exception e) {
            logger.error("Failed to send to DLQ: {}", e.getMessage(), e);
        }
    }

    private LedgerEntry.Direction mapTypeToDirection(String type) {
        return switch (type) {
            case "DEBIT" -> LedgerEntry.Direction.DEBIT;
            case "CREDIT" -> LedgerEntry.Direction.CREDIT;
            default -> LedgerEntry.Direction.DEBIT; // default for TRANSFER
        };
    }
}
