package com.Project.CancellationService.Dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class CancellationRequestDTO {

    @NotNull(message = "Booking ID cannot be null")
    @Min(value = 1, message = "Booking ID must be positive")
    private Integer bookingId;

    @NotNull(message = "Tickets to cancel cannot be null")
    @Min(value = 1, message = "Must cancel at least one ticket")
    private Integer ticketsToCancel;

    // Constructors
    public CancellationRequestDTO() {}

    public CancellationRequestDTO(Integer bookingId, Integer ticketsToCancel) {
        this.bookingId = bookingId;
        this.ticketsToCancel = ticketsToCancel;
    }

    // Getters and setters
    public Integer getBookingId() {
        return bookingId;
    }

    public void setBookingId(Integer bookingId) {
        this.bookingId = bookingId;
    }

    public Integer getTicketsToCancel() {
        return ticketsToCancel;
    }

    public void setTicketsToCancel(Integer ticketsToCancel) {
        this.ticketsToCancel = ticketsToCancel;
    }
}

