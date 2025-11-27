// PaymentResponseDTO.java
package com.Project.BookingService.dto;

import java.util.List;

public class PaymentResponseDTO {
    private String status;
    private String message;
    private String sessionId;
    private String sessionUrl;
    
    // Additional fields for booking integration
    private Integer bookingId;
    private String bookingReference;
    private List<Integer> trainIds;

    public PaymentResponseDTO() {}

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getSessionUrl() {
        return sessionUrl;
    }

    public void setSessionUrl(String sessionUrl) {
        this.sessionUrl = sessionUrl;
    }

    public Integer getBookingId() {
        return bookingId;
    }

    public void setBookingId(Integer bookingId) {
        this.bookingId = bookingId;
    }

    public String getBookingReference() {
        return bookingReference;
    }

    public void setBookingReference(String bookingReference) {
        this.bookingReference = bookingReference;
    }

    public List<Integer> getTrainIds() {
        return trainIds;
    }

    public void setTrainIds(List<Integer> trainIds) {
        this.trainIds = trainIds;
    }
}

