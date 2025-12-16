package com.fintech.recon.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fintech.common.event.DlqEnvelope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Service for replaying DLQ messages
 */
@Service
public class DlqReplayService {

    private static final Logger logger = LoggerFactory.getLogger(DlqReplayService.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${topics.transactionsIncoming}")
    private String transactionsIncomingTopic;

    private final List<DlqEnvelope> dlqBuffer = new ArrayList<>();
    private final AtomicInteger replayedCount = new AtomicInteger(0);

    public DlqReplayService(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * Replay DLQ messages back to the main topic
     */
    public int replayDlqMessages(int limit) {
        logger.info("Starting DLQ replay with limit: {}", limit);
        
        // In a production system, you would:
        // 1. Consume from DLQ topic with a specific consumer
        // 2. Validate if the message should be retried
        // 3. Republish to original topic
        // 4. Track replay status
        
        // For this demo, we'll simulate the replay mechanism
        int replayed = 0;
        
        synchronized (dlqBuffer) {
            int toReplay = Math.min(limit, dlqBuffer.size());
            
            for (int i = 0; i < toReplay; i++) {
                DlqEnvelope envelope = dlqBuffer.get(i);
                try {
                    String eventJson = objectMapper.writeValueAsString(envelope.getOriginalEvent());
                    kafkaTemplate.send(transactionsIncomingTopic, 
                            envelope.getOriginalEvent().getAccountId(), 
                            eventJson);
                    replayed++;
                    logger.info("Replayed DLQ message with eventId: {}", 
                            envelope.getOriginalEvent().getEventId());
                } catch (Exception e) {
                    logger.error("Failed to replay DLQ message: {}", e.getMessage());
                }
            }
            
            // Remove replayed messages from buffer
            dlqBuffer.subList(0, toReplay).clear();
        }
        
        logger.info("DLQ replay complete. Replayed {} messages", replayed);
        return replayed;
    }

    /**
     * Listen to DLQ topic and buffer messages for potential replay
     */
    @KafkaListener(topics = "${topics.transactionsDlq}", groupId = "${spring.kafka.consumer.group-id}")
    public void consumeDlq(String message) {
        try {
            DlqEnvelope envelope = objectMapper.readValue(message, DlqEnvelope.class);
            synchronized (dlqBuffer) {
                dlqBuffer.add(envelope);
                logger.info("Added DLQ message to buffer. EventId: {}, Buffer size: {}", 
                        envelope.getOriginalEvent().getEventId(), dlqBuffer.size());
            }
        } catch (Exception e) {
            logger.error("Error processing DLQ message: {}", e.getMessage());
        }
    }
}
