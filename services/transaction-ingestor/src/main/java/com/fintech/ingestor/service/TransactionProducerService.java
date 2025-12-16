package com.fintech.ingestor.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fintech.common.dto.TransactionRequest;
import com.fintech.common.dto.TransactionResponse;
import com.fintech.common.event.TransactionEvent;
import com.fintech.common.event.TransactionType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
public class TransactionProducerService {

    private static final Logger logger = LoggerFactory.getLogger(TransactionProducerService.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${topics.transactionsIncoming}")
    private String transactionsIncomingTopic;

    public TransactionProducerService(KafkaTemplate<String, String> kafkaTemplate, 
                                     ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    public TransactionResponse publishTransaction(TransactionRequest request) {
        // Validate amount
        validateAmount(request.getAmount());

        // Create event
        TransactionEvent event = new TransactionEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setIdempotencyKey(request.getIdempotencyKey());
        event.setCustomerId(request.getCustomerId());
        event.setAccountId(request.getAccountId());
        event.setType(TransactionType.valueOf(request.getType().toUpperCase()));
        event.setAmount(request.getAmount());
        event.setCurrency(request.getCurrency());
        event.setOccurredAt(Instant.now());
        event.setMetadata(request.getMetadata());

        try {
            // Serialize event to JSON
            String eventJson = objectMapper.writeValueAsString(event);
            
            // Publish to Kafka with accountId as key (for ordering per account)
            CompletableFuture<SendResult<String, String>> future = 
                kafkaTemplate.send(transactionsIncomingTopic, event.getAccountId(), eventJson);

            future.whenComplete((result, ex) -> {
                if (ex == null) {
                    logger.info("Published event {} to topic {} partition {} offset {}",
                            event.getEventId(),
                            transactionsIncomingTopic,
                            result.getRecordMetadata().partition(),
                            result.getRecordMetadata().offset());
                } else {
                    logger.error("Failed to publish event {}: {}", event.getEventId(), ex.getMessage());
                }
            });

            // Return response immediately (fire and forget with async confirmation)
            return new TransactionResponse(true, event.getEventId(), "RECEIVED");

        } catch (Exception e) {
            logger.error("Error serializing or publishing event: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to publish transaction", e);
        }
    }

    private void validateAmount(String amount) {
        try {
            BigDecimal amountDecimal = new BigDecimal(amount);
            if (amountDecimal.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Amount must be positive");
            }
            // Validate scale (max 2 decimal places for USD)
            if (amountDecimal.scale() > 2) {
                throw new IllegalArgumentException("Amount cannot have more than 2 decimal places");
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid amount format", e);
        }
    }
}
