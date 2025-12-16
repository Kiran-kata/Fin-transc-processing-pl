package com.fintech.common.event;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/**
 * DLQ envelope for failed message processing
 */
public class DlqEnvelope {

    @JsonProperty("failedAt")
    @NotNull
    private Instant failedAt;

    @JsonProperty("service")
    @NotBlank
    private String service;

    @JsonProperty("topic")
    @NotBlank
    private String topic;

    @JsonProperty("classification")
    @NotNull
    private FailureClassification classification;

    @JsonProperty("errorMessage")
    private String errorMessage;

    @JsonProperty("retryCount")
    private Integer retryCount;

    @JsonProperty("originalEvent")
    @NotNull
    private TransactionEvent originalEvent;

    // Constructors
    public DlqEnvelope() {
        this.failedAt = Instant.now();
    }

    // Getters and Setters
    public Instant getFailedAt() {
        return failedAt;
    }

    public void setFailedAt(Instant failedAt) {
        this.failedAt = failedAt;
    }

    public String getService() {
        return service;
    }

    public void setService(String service) {
        this.service = service;
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }

    public FailureClassification getClassification() {
        return classification;
    }

    public void setClassification(FailureClassification classification) {
        this.classification = classification;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public Integer getRetryCount() {
        return retryCount;
    }

    public void setRetryCount(Integer retryCount) {
        this.retryCount = retryCount;
    }

    public TransactionEvent getOriginalEvent() {
        return originalEvent;
    }

    public void setOriginalEvent(TransactionEvent originalEvent) {
        this.originalEvent = originalEvent;
    }
}
