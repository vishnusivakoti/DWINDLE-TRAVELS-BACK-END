package com.Project.feign;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "BOOKINGSERVICE", url = "${booking.service.url:http://localhost:8081}")
public interface BookingServiceClient {
    
    @PutMapping("/booking/payment/confirm/{sessionId}")
    ResponseEntity<String> confirmBookingPayment(
            @PathVariable("sessionId") String sessionId,
            @RequestParam("paymentStatus") String paymentStatus
    );
}
