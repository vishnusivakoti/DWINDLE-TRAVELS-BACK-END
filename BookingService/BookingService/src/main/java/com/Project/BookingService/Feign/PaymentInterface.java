package com.Project.BookingService.Feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import com.Project.BookingService.dto.PaymentRequestDTO;
import com.Project.BookingService.dto.PaymentResponseDTO;

@FeignClient(name = "PAYMENT", path = "/payment")
public interface PaymentInterface {
    
    @PostMapping("/checkout")
    ResponseEntity<PaymentResponseDTO> checkout(@RequestBody PaymentRequestDTO paymentRequest);
}
