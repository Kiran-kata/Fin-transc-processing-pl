package com.fintech.common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

/**
 * REST request for transaction submission
 */
public class TransactionRequest {

    @JsonProperty("idempotencyKey")
    @NotBlank
    private String idempotencyKey;

    @JsonProperty("customerId")
    @NotBlank
    private String customerId;

    @JsonProperty("accountId")
    @NotBlank
    private String accountId;

    @JsonProperty("type")
    @NotBlank
    private String type;

    @JsonProperty("amount")
    @NotBlank
    private String amount;

    @JsonProperty("currency")
    @NotBlank
    private String currency;

    @JsonProperty("metadata")
    private Map<String, String> metadata;

    // Getters and Setters
    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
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

    public String getType() {
        return type;
    }

    public void setType(String type) {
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

    public Map<String, String> getMetadata() {
        return metadata;
    }

    public void setMetadata(Map<String, String> metadata) {
        this.metadata = metadata;
    }
}
