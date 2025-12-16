package com.fintech.common.event;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Canonical event for transaction ingestion.
 * Represents a financial transaction flowing through the system.
 */
public class TransactionEvent {

    @JsonProperty("schemaVersion")
    @NotNull
    private Integer schemaVersion = 1;

    @JsonProperty("eventId")
    @NotBlank
    private String eventId;

    @JsonProperty("idempotencyKey")
    @NotBlank
    private String idempotencyKey;

    @JsonProperty("transactionId")
    private String transactionId;

    @JsonProperty("customerId")
    @NotBlank
    private String customerId;

    @JsonProperty("accountId")
    @NotBlank
    private String accountId;

    @JsonProperty("type")
    @NotNull
    private TransactionType type;

    @JsonProperty("amount")
    @NotBlank
    private String amount;  // String to avoid float precision issues

    @JsonProperty("currency")
    @NotBlank
    private String currency;

    @JsonProperty("occurredAt")
    @NotNull
    private Instant occurredAt;

    @JsonProperty("metadata")
    private Map<String, String> metadata;

    // Constructors
    public TransactionEvent() {
        this.eventId = UUID.randomUUID().toString();
        this.occurredAt = Instant.now();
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

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public String getAccountId() {
        return accountId;
    }

    public void setAccountId(String accountId) {
        this.accountId = accountId;
    }

    public TransactionType getType() {
        return type;
    }

    public void setType(TransactionType type) {
        this.type = type;
    }

    public String getAmount() {
        return amount;
    }

    public void setAmount(String amount) {
        this.amount = amount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(Instant occurredAt) {
        this.occurredAt = occurredAt;
    }

    public Map<String, String> getMetadata() {
        return metadata;
    }

    public void setMetadata(Map<String, String> metadata) {
        this.metadata = metadata;
    }

    /**
     * Convenience method to get amount as BigDecimal
     */
    public BigDecimal getAmountDecimal() {
        return new BigDecimal(amount);
    }
}
