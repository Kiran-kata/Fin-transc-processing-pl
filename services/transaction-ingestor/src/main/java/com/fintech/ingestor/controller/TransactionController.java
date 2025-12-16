package com.fintech.ingestor.controller;

import com.fintech.common.dto.TransactionRequest;
import com.fintech.common.dto.TransactionResponse;
import com.fintech.ingestor.service.TransactionProducerService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

    private static final Logger logger = LoggerFactory.getLogger(TransactionController.class);

    private final TransactionProducerService producerService;

    public TransactionController(TransactionProducerService producerService) {
        this.producerService = producerService;
    }

    @PostMapping
    public ResponseEntity<TransactionResponse> submitTransaction(
            @Valid @RequestBody TransactionRequest request) {
        
        logger.info("Received transaction request with idempotencyKey: {}", request.getIdempotencyKey());
        
        try {
            TransactionResponse response = producerService.publishTransaction(request);
            logger.info("Successfully published transaction with eventId: {}", response.getEventId());
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("Failed to process transaction: {}", e.getMessage(), e);
            TransactionResponse errorResponse = new TransactionResponse();
            errorResponse.setAccepted(false);
            errorResponse.setStatus("ERROR");
            errorResponse.setMessage("Failed to process transaction: " + e.getMessage());
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Transaction Ingestor is healthy");
    }
}
