package com.Project.BookingService.Dao;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.Project.BookingService.Model.Booking;


@Repository
public interface BookingDao extends JpaRepository<Booking, Integer>{
	
	Optional<Booking> findByPaymentSessionId(String paymentSessionId);
	List<Booking> findByUsernameOrderByBookingDateTimeDesc(String username);
    
    // Find booking by booking reference
    Optional<Booking> findByBookingReference(String bookingReference);
    
    // Find bookings by username and status
    @Query("SELECT b FROM Booking b WHERE b.username = :username AND b.bookingStatus = :status ORDER BY b.bookingDateTime DESC")
    List<Booking> findByUsernameAndStatus(@Param("username") String username, @Param("status") com.Project.BookingService.Model.BookingStatus status);
}

