package com.Project.CancellationService.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "BOOKINGSERVICE", url = "${booking.service.url}")
public interface BookingServiceClient {

    // Calls booking service to cancel tickets for a booking
    @PutMapping("/booking/user/{bookingId}/cancel")
    ResponseEntity<String> cancelBooking(
        @PathVariable("bookingId") Integer bookingId,
        @RequestParam("ticketsToCancel") Integer ticketsToCancel);
}
