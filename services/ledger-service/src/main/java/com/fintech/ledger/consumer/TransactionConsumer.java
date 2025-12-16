package com.fintech.ledger.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fintech.common.event.FailureClassification;
import com.fintech.common.event.TransactionEvent;
import com.fintech.ledger.service.LedgerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
public class TransactionConsumer {

    private static final Logger logger = LoggerFactory.getLogger(TransactionConsumer.class);

    private final LedgerService ledgerService;
    private final ObjectMapper objectMapper;

    @Value("${retry.maxAttempts}")
    private int maxRetryAttempts;

    @Value("${retry.backoffMs}")
    private long backoffMs;

    public TransactionConsumer(LedgerService ledgerService, ObjectMapper objectMapper) {
        this.ledgerService = ledgerService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "${topics.transactionsIncoming}", groupId = "${spring.kafka.consumer.group-id}")
    public void consume(@Payload String message,
                       @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
                       @Header(KafkaHeaders.OFFSET) long offset,
                       Acknowledgment acknowledgment) {
        
        logger.info("Received message from partition {} offset {}", partition, offset);

        TransactionEvent event = null;
        int retryCount = 0;
        boolean processed = false;

        try {
            event = objectMapper.readValue(message, TransactionEvent.class);
            logger.info("Processing event: {} with idempotencyKey: {}", 
                    event.getEventId(), event.getIdempotencyKey());

            // Retry loop with exponential backoff
            while (!processed && retryCount < maxRetryAttempts) {
                try {
                    ledgerService.processTransaction(event);
                    processed = true;
                    logger.info("Successfully processed event: {}", event.getEventId());
                } catch (Exception e) {
                    retryCount++;
                    logger.warn("Attempt {} failed for event {}: {}", 
                            retryCount, event.getEventId(), e.getMessage());

                    if (retryCount < maxRetryAttempts) {
                        long sleepTime = backoffMs * (long) Math.pow(2, retryCount - 1);
                        logger.info("Retrying after {}ms", sleepTime);
                        Thread.sleep(sleepTime);
                    } else {
                        // Max retries exceeded, send to DLQ
                        FailureClassification classification = classifyFailure(e);
                        ledgerService.sendToDlq(event, e.getMessage(), classification, retryCount);
                        logger.error("Max retries exceeded for event {}. Sent to DLQ", event.getEventId());
                    }
                }
            }

            // Acknowledge message after processing (or after sending to DLQ)
            acknowledgment.acknowledge();
            logger.debug("Acknowledged offset {}", offset);

        } catch (Exception e) {
            logger.error("Fatal error processing message: {}", e.getMessage(), e);
            
            // Send to DLQ if we can parse the event
            if (event != null) {
                ledgerService.sendToDlq(event, e.getMessage(), 
                        FailureClassification.PERMANENT, retryCount);
            }
            
            // Still acknowledge to move forward (message is in DLQ)
            acknowledgment.acknowledge();
        }
    }

    private FailureClassification classifyFailure(Exception e) {
        String message = e.getMessage().toLowerCase();
        
        // Classify based on exception type and message
        if (message.contains("timeout") || 
            message.contains("connection") || 
            message.contains("network")) {
            return FailureClassification.TRANSIENT;
        }
        
        // Validation errors are permanent
        if (e instanceof IllegalArgumentException) {
            return FailureClassification.PERMANENT;
        }
        
        // Default to transient for database errors (might be temporary)
        return FailureClassification.TRANSIENT;
    }
}
