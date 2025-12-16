package com.fintech.common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

/**
 * REST response for transaction submission
 */
public class TransactionResponse {

    @JsonProperty("accepted")
    private Boolean accepted;

    @JsonProperty("eventId")
    private String eventId;

    @JsonProperty("status")
    private String status;

    @JsonProperty("receivedAt")
    private Instant receivedAt;

    @JsonProperty("message")
    private String message;

    // Constructors
    public TransactionResponse() {
    }

    public TransactionResponse(Boolean accepted, String eventId, String status) {
        this.accepted = accepted;
        this.eventId = eventId;
        this.status = status;
        this.receivedAt = Instant.now();
    }

    // Getters and Setters
    public Boolean getAccepted() {
        return accepted;
    }

    public void setAccepted(Boolean accepted) {
        this.accepted = accepted;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public void setReceivedAt(Instant receivedAt) {
        this.receivedAt = receivedAt;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
