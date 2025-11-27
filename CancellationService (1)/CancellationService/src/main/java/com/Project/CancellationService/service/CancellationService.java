package com.Project.CancellationService.service;

import com.Project.CancellationService.Dto.CancellationRequestDTO;
import com.Project.CancellationService.entity.Cancellation;
import com.Project.CancellationService.feign.BookingServiceClient;
import com.Project.CancellationService.repository.CancellationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CancellationService {

    @Autowired
    private BookingServiceClient bookingServiceClient;

    @Autowired
    private CancellationRepository cancellationRepository;

    public ResponseEntity<String> cancelTickets(CancellationRequestDTO request) {
        // Call booking service to cancel tickets
        ResponseEntity<String> bookingResponse =
                bookingServiceClient.cancelBooking(request.getBookingId(), request.getTicketsToCancel());

        if (!bookingResponse.getStatusCode().is2xxSuccessful()) {
            return ResponseEntity.status(bookingResponse.getStatusCode())
                    .body("Failed to cancel booking: " + bookingResponse.getBody());
        }

        // Save cancellation record
        Cancellation cancellation = new Cancellation();
        cancellation.setBookingId(request.getBookingId());
        cancellation.setTicketsCancelled(request.getTicketsToCancel());
        cancellationRepository.save(cancellation);

        return ResponseEntity.ok("Cancellation successful for bookingId " + request.getBookingId());
    }
}
