package com.fintech.recon.controller;

import com.fintech.recon.dto.ReconciliationReport;
import com.fintech.recon.service.ReconciliationService;
import com.fintech.recon.service.DlqReplayService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/recon")
public class ReconciliationController {

    private static final Logger logger = LoggerFactory.getLogger(ReconciliationController.class);

    private final ReconciliationService reconciliationService;
    private final DlqReplayService dlqReplayService;

    public ReconciliationController(ReconciliationService reconciliationService,
                                   DlqReplayService dlqReplayService) {
        this.reconciliationService = reconciliationService;
        this.dlqReplayService = dlqReplayService;
    }

    @GetMapping("/report")
    public ResponseEntity<ReconciliationReport> getReconciliationReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        
        logger.info("Reconciliation report requested for range: {} to {}", from, to);
        
        try {
            ReconciliationReport report = reconciliationService.reconcile(from, to);
            return ResponseEntity.ok(report);
        } catch (Exception e) {
            logger.error("Error generating reconciliation report: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }

    @PostMapping("/replay/dlq")
    public ResponseEntity<Map<String, Object>> replayDlq(
            @RequestParam(defaultValue = "100") int limit) {
        
        logger.info("DLQ replay requested with limit: {}", limit);
        
        try {
            int replayed = dlqReplayService.replayDlqMessages(limit);
            Map<String, Object> response = Map.of(
                    "replayed", replayed,
                    "status", "success"
            );
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("Error replaying DLQ messages: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Recon Service is healthy");
    }
}
