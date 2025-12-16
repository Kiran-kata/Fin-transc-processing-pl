package com.fintech.common.event;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;

/**
 * Fraud decision event published after fraud analysis
 */
public class FraudDecisionEvent {

    @JsonProperty("schemaVersion")
    @NotNull
    private Integer schemaVersion = 1;

    @JsonProperty("eventId")
    @NotBlank
    private String eventId;

    @JsonProperty("accountId")
    @NotBlank
    private String accountId;

    @JsonProperty("transactionId")
    private String transactionId;

    @JsonProperty("riskScore")
    @NotNull
    private Integer riskScore;

    @JsonProperty("decision")
    @NotNull
    private FraudDecision decision;

    @JsonProperty("rulesTriggered")
    private List<String> rulesTriggered;

    @JsonProperty("decidedAt")
    @NotNull
    private Instant decidedAt;

    // Constructors
    public FraudDecisionEvent() {
        this.decidedAt = Instant.now();
    }

    // Getters and Setters
    public Integer getSchemaVersion() {
        return schemaVersion;
    }

    public void setSchemaVersion(Integer schemaVersion) {
        this.schemaVersion = schemaVersion;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getAccountId() {
        return accountId;
    }

    public void setAccountId(String accountId) {
        this.accountId = accountId;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

    public Integer getRiskScore() {
        return riskScore;
    }

    public void setRiskScore(Integer riskScore) {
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

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public void setDecidedAt(Instant decidedAt) {
        this.decidedAt = decidedAt;
    }
}
