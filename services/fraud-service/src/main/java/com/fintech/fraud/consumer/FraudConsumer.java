package com.fintech.fraud.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fintech.common.event.FraudDecisionEvent;
import com.fintech.common.event.TransactionEvent;
import com.fintech.fraud.service.FraudRulesEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class FraudConsumer {

    private static final Logger logger = LoggerFactory.getLogger(FraudConsumer.class);

    private final FraudRulesEngine rulesEngine;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${topics.fraudDecisions}")
    private String fraudDecisionsTopic;

    public FraudConsumer(FraudRulesEngine rulesEngine,
                        KafkaTemplate<String, String> kafkaTemplate,
                        ObjectMapper objectMapper) {
        this.rulesEngine = rulesEngine;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "${topics.transactionsIncoming}", groupId = "${spring.kafka.consumer.group-id}")
    public void consume(@Payload String message,
                       @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
                       @Header(KafkaHeaders.OFFSET) long offset) {
        
        logger.info("Received transaction from partition {} offset {}", partition, offset);

        try {
            TransactionEvent event = objectMapper.readValue(message, TransactionEvent.class);
            logger.info("Analyzing transaction event: {}", event.getEventId());

            // Run fraud evaluation
            FraudRulesEngine.FraudEvaluation evaluation = rulesEngine.evaluateTransaction(event);

            // Create fraud decision event
            FraudDecisionEvent decision = new FraudDecisionEvent();
            decision.setEventId(event.getEventId());
            decision.setAccountId(event.getAccountId());
            decision.setTransactionId(event.getTransactionId());
            decision.setRiskScore(evaluation.getRiskScore());
            decision.setDecision(evaluation.getDecision());
            decision.setRulesTriggered(evaluation.getRulesTriggered());
            decision.setDecidedAt(Instant.now());

            // Publish decision
            String decisionJson = objectMapper.writeValueAsString(decision);
            kafkaTemplate.send(fraudDecisionsTopic, event.getAccountId(), decisionJson);

            logger.info("Published fraud decision for event {}: {} (score: {})",
                    event.getEventId(), evaluation.getDecision(), evaluation.getRiskScore());

        } catch (Exception e) {
            logger.error("Error processing fraud check: {}", e.getMessage(), e);
        }
    }
}
