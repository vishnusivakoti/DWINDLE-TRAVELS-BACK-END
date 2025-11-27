package com.Project.BookingService.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class BookingResponseDTO {
    
    private Integer bookingId;
    private String bookingReference;
    private String passengerName;
    private Integer age;
    private String gender;
    private Integer numberOfTickets;
    private LocalDate travelDate;
    private String source;
    private String destination;
    private Double totalAmount;
    private String bookingStatus;
    private LocalDateTime bookingDateTime;
    private String routeDescription;
    private String routeType;
    private String username;
    private LocalDateTime actualDepartureTime;
    private LocalDateTime actualArrivalTime;
    private LocalDateTime preferredDepartureTime;
    private LocalDateTime preferredArrivalTime;
    private String routeId;
    private List<Integer> trainIds;
    private Integer isPaid;
    
    // Constructors
    public BookingResponseDTO() {}
    
    public BookingResponseDTO(Integer bookingId, String bookingReference, String passengerName, 
                             Integer age, String gender, Integer numberOfTickets, LocalDate travelDate,
                             String source, String destination, Double totalAmount, String bookingStatus,
                             LocalDateTime bookingDateTime, String username) {
        this.bookingId = bookingId;
        this.bookingReference = bookingReference;
        this.passengerName = passengerName;
        this.age = age;
        this.gender = gender;
        this.numberOfTickets = numberOfTickets;
        this.travelDate = travelDate;
        this.source = source;
        this.destination = destination;
        this.totalAmount = totalAmount;
        this.bookingStatus = bookingStatus;
        this.bookingDateTime = bookingDateTime;
        this.username = username;
    }
    
    // Getters and Setters
    public Integer getBookingId() { return bookingId; }
    public void setBookingId(Integer bookingId) { this.bookingId = bookingId; }
    
    public String getBookingReference() { return bookingReference; }
    public void setBookingReference(String bookingReference) { this.bookingReference = bookingReference; }
    
    public String getPassengerName() { return passengerName; }
    public void setPassengerName(String passengerName) { this.passengerName = passengerName; }
    
    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }
    
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    
    public Integer getNumberOfTickets() { return numberOfTickets; }
    public void setNumberOfTickets(Integer numberOfTickets) { this.numberOfTickets = numberOfTickets; }
    
    public LocalDate getTravelDate() { return travelDate; }
    public void setTravelDate(LocalDate travelDate) { this.travelDate = travelDate; }
    
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    
    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }
    
    public Double getTotalAmount() { return totalAmount; }
    public void setTotalAmount(Double totalAmount) { this.totalAmount = totalAmount; }
    
    public String getBookingStatus() { return bookingStatus; }
    public void setBookingStatus(String bookingStatus) { this.bookingStatus = bookingStatus; }
    
    public LocalDateTime getBookingDateTime() { return bookingDateTime; }
    public void setBookingDateTime(LocalDateTime bookingDateTime) { this.bookingDateTime = bookingDateTime; }
    
    public String getRouteDescription() { return routeDescription; }
    public void setRouteDescription(String routeDescription) { this.routeDescription = routeDescription; }
    
    public String getRouteType() { return routeType; }
    public void setRouteType(String routeType) { this.routeType = routeType; }
    
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    
    public LocalDateTime getActualDepartureTime() { return actualDepartureTime; }
    public void setActualDepartureTime(LocalDateTime actualDepartureTime) { 
        this.actualDepartureTime = actualDepartureTime; 
    }
    
    public LocalDateTime getActualArrivalTime() { return actualArrivalTime; }
    public void setActualArrivalTime(LocalDateTime actualArrivalTime) { 
        this.actualArrivalTime = actualArrivalTime; 
    }
    
    public LocalDateTime getPreferredDepartureTime() { return preferredDepartureTime; }
    public void setPreferredDepartureTime(LocalDateTime preferredDepartureTime) { 
        this.preferredDepartureTime = preferredDepartureTime; 
    }
    
    public LocalDateTime getPreferredArrivalTime() { return preferredArrivalTime; }
    public void setPreferredArrivalTime(LocalDateTime preferredArrivalTime) { 
        this.preferredArrivalTime = preferredArrivalTime; 
    }
    
    public String getRouteId() { return routeId; }
    public void setRouteId(String routeId) { this.routeId = routeId; }
    
    public List<Integer> getTrainIds() { return trainIds; }
    public void setTrainIds(List<Integer> trainIds) { this.trainIds = trainIds; }
    
    public Integer getIsPaid() { return isPaid; }
    public void setIsPaid(Integer isPaid) { this.isPaid = isPaid; }
    
    @Override
    public String toString() {
        return "BookingResponseDTO{" +
                "bookingId=" + bookingId +
                ", bookingReference='" + bookingReference + '\'' +
                ", passengerName='" + passengerName + '\'' +
                ", age=" + age +
                ", gender='" + gender + '\'' +
                ", numberOfTickets=" + numberOfTickets +
                ", travelDate=" + travelDate +
                ", source='" + source + '\'' +
                ", destination='" + destination + '\'' +
                ", totalAmount=" + totalAmount +
                ", bookingStatus='" + bookingStatus + '\'' +
                ", bookingDateTime=" + bookingDateTime +
                ", routeDescription='" + routeDescription + '\'' +
                ", routeType='" + routeType + '\'' +
                ", username='" + username + '\'' +
                ", actualDepartureTime=" + actualDepartureTime +
                ", actualArrivalTime=" + actualArrivalTime +
                ", routeId='" + routeId + '\'' +
                ", trainIds=" + trainIds +
                ", isPaid=" + isPaid +
                '}';
    }
    
    /**
     * Check if booking is confirmed
     */
    public boolean isConfirmed() {
        return "CONFIRMED".equals(this.bookingStatus);
    }
    
    /**
     * Check if booking is pending
     */
    public boolean isPending() {
        return "PENDING".equals(this.bookingStatus);
    }
    
    /**
     * Check if booking is cancelled
     */
    public boolean isCancelled() {
        return "CANCELLED".equals(this.bookingStatus);
    }
    
    /**
     * Check if payment is completed
     */
    public boolean isPaymentCompleted() {
        return isPaid != null && isPaid == 1;
    }
    
    /**
     * Get formatted booking reference for display
     */
    public String getFormattedBookingReference() {
        return bookingReference != null ? bookingReference.toUpperCase() : "";
    }
    
    /**
     * Get route type as enum-like string
     */
    public String getRouteTypeDisplay() {
        if ("DIRECT".equals(routeType)) {
            return "Direct Train";
        } else if ("CONNECTING".equals(routeType)) {
            return "Connecting Trains";
        }
        return routeType;
    }
    
    /**
     * Get booking status with proper formatting
     */
    public String getBookingStatusDisplay() {
        if (bookingStatus == null) return "Unknown";
        
        switch (bookingStatus.toUpperCase()) {
            case "CONFIRMED":
                return "Confirmed";
            case "PENDING":
                return "Pending";
            case "CANCELLED":
                return "Cancelled";
            default:
                return bookingStatus;
        }
    }
}
