package com.fintech.fraud.service;

import com.fintech.common.event.FraudDecision;
import com.fintech.common.event.TransactionEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Rule-based fraud detection engine
 */
@Service
public class FraudRulesEngine {

    private static final Logger logger = LoggerFactory.getLogger(FraudRulesEngine.class);

    @Value("${fraudRules.highAmountThreshold}")
    private BigDecimal highAmountThreshold;

    @Value("${fraudRules.reviewAmountThreshold}")
    private BigDecimal reviewAmountThreshold;

    // In-memory tracking for rapid attempts (in production, use Redis)
    private final Map<String, List<Instant>> accountActivityTracker = new ConcurrentHashMap<>();

    /**
     * Evaluate transaction against fraud rules
     */
    public FraudEvaluation evaluateTransaction(TransactionEvent event) {
        FraudEvaluation evaluation = new FraudEvaluation();
        int riskScore = 0;
        List<String> rulesTriggered = new ArrayList<>();

        rulesTriggered.add("BASELINE_CHECKS");

        // Rule 1: High amount
        BigDecimal amount = event.getAmountDecimal();
        if (amount.compareTo(highAmountThreshold) > 0) {
            riskScore += 40;
            rulesTriggered.add("HIGH_AMOUNT");
            logger.info("Rule triggered: HIGH_AMOUNT for event {} (amount: {})", 
                    event.getEventId(), amount);
        } else if (amount.compareTo(reviewAmountThreshold) > 0) {
            riskScore += 20;
            rulesTriggered.add("MEDIUM_AMOUNT");
        }

        // Rule 2: Suspicious country
        Map<String, String> metadata = event.getMetadata();
        if (metadata != null && metadata.containsKey("country")) {
            String country = metadata.get("country");
            if (isSuspiciousCountry(country)) {
                riskScore += 50;
                rulesTriggered.add("SUSPICIOUS_COUNTRY");
                logger.info("Rule triggered: SUSPICIOUS_COUNTRY for event {} (country: {})", 
                        event.getEventId(), country);
            }
        }

        // Rule 3: Rapid repeated attempts
        if (isRapidAttempt(event.getAccountId())) {
            riskScore += 30;
            rulesTriggered.add("RAPID_ATTEMPTS");
            logger.info("Rule triggered: RAPID_ATTEMPTS for event {} (account: {})", 
                    event.getEventId(), event.getAccountId());
        }

        // Determine decision based on risk score
        FraudDecision decision;
        if (riskScore >= 70) {
            decision = FraudDecision.BLOCK;
        } else if (riskScore >= 40) {
            decision = FraudDecision.REVIEW;
        } else {
            decision = FraudDecision.ALLOW;
        }

        evaluation.setRiskScore(riskScore);
        evaluation.setDecision(decision);
        evaluation.setRulesTriggered(rulesTriggered);

        logger.info("Fraud evaluation for event {}: score={}, decision={}", 
                event.getEventId(), riskScore, decision);

        return evaluation;
    }

    private boolean isSuspiciousCountry(String country) {
        // Simple list - in production, use a more sophisticated approach
        List<String> suspiciousList = List.of("XX", "YY", "ZZ");
        return suspiciousList.contains(country.toUpperCase());
    }

    private boolean isRapidAttempt(String accountId) {
        Instant now = Instant.now();
        Instant twoMinutesAgo = now.minus(2, ChronoUnit.MINUTES);

        // Get or create activity list for this account
        List<Instant> activities = accountActivityTracker.computeIfAbsent(
                accountId, k -> new ArrayList<>());

        // Remove old entries
        activities.removeIf(instant -> instant.isBefore(twoMinutesAgo));

        // Add current attempt
        activities.add(now);

        // Check if more than 3 attempts in 2 minutes
        return activities.size() > 3;
    }

    public static class FraudEvaluation {
        private int riskScore;
        private FraudDecision decision;
        private List<String> rulesTriggered;

        public int getRiskScore() {
            return riskScore;
        }

        public void setRiskScore(int riskScore) {
            this.riskScore = riskScore;
        }

        public FraudDecision getDecision() {
            return decision;
        }

        public void setDecision(FraudDecision decision) {
            this.decision = decision;
        }

        public List<String> getRulesTriggered() {
            return rulesTriggered;
        }

        public void setRulesTriggered(List<String> rulesTriggered) {
            this.rulesTriggered = rulesTriggered;
        }
    }
}
