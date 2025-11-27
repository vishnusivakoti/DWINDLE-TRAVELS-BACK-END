package com.Project.CancellationService.controller;

import com.Project.CancellationService.Dto.CancellationRequestDTO;
import com.Project.CancellationService.service.CancellationService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cancellation")
public class CancellationController {

    @Autowired
    private CancellationService cancellationService;

    @PutMapping("user/cancel")
    public ResponseEntity<String> cancelBooking(
            @Valid @RequestBody CancellationRequestDTO cancellationRequest) {

        // Validation handled by @Valid and DTO constraints

        return cancellationService.cancelTickets(cancellationRequest);
    }
}
