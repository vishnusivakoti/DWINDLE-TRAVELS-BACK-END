package com.Project.BookingService.Controller;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.format.annotation.DateTimeFormat;


import com.Project.BookingService.Feign.ApiGatewayInterface;
import com.Project.BookingService.Service.BookingService;
import com.Project.BookingService.dto.BookingRequestDTO;
import com.Project.BookingService.dto.BookingResponseDTO;
import com.Project.BookingService.dto.PaymentResponseDTO;
import com.Project.BookingService.dto.RouteConnectionDTO;

@RestController
@RequestMapping("/booking")
public class BookingController {
    
    private static final Logger logger = LoggerFactory.getLogger(BookingController.class);
    
    @Autowired
    private BookingService bookingService;
    
    @Autowired
    private ApiGatewayInterface apiGatewayClient;
    
    
    
    /**
     * Book a direct train (no connections)
     */
    
    @PutMapping("/payment/confirm/{sessionId}")
    ResponseEntity<String> confirmBookingPayment(
            @PathVariable("sessionId") String sessionId,
            @RequestParam("paymentStatus") String paymentStatus
    ){
    	return bookingService.confirmBookingPayment(sessionId,paymentStatus);
    }
    @PostMapping("/user/book/direct")
    public ResponseEntity<PaymentResponseDTO> bookDirectTrain(
            @RequestBody BookingRequestDTO bookingRequest,
            BindingResult bindingResult,
            @RequestHeader("Authorization") String authHeader) {
        
        if (bindingResult.hasErrors()) {
            logger.warn("Validation errors in booking request: {}", bindingResult.getAllErrors());
            PaymentResponseDTO errorResponse = new PaymentResponseDTO();
            errorResponse.setStatus("VALIDATION_ERROR");
            errorResponse.setMessage("Validation failed: " + bindingResult.getAllErrors().toString());
            return ResponseEntity.badRequest().body(errorResponse);
        }
        
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            logger.warn("Unauthorized access attempt - missing or invalid token");
            PaymentResponseDTO errorResponse = new PaymentResponseDTO();
            errorResponse.setStatus("UNAUTHORIZED");
            errorResponse.setMessage("Missing or invalid authorization token");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(errorResponse);
        }
        
        String token = authHeader.substring(7); // Remove "Bearer " prefix
        bookingRequest.setToken(token);
        
        logger.info("Direct booking request received for {} from {} to {} on {}",
                bookingRequest.getName(), bookingRequest.getSource(),
                bookingRequest.getDestination(), bookingRequest.getTravelDate());
        
        bookingRequest.setIsRouteBooking(false);
        return bookingService.bookDirectTrain(bookingRequest);
    }
    @GetMapping("user/routes/search")
    public ResponseEntity<List<RouteConnectionDTO>> searchAvailableRoutes(
            @RequestParam String source,
            @RequestParam String destination,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) String travelDate,
            @RequestParam(defaultValue = "2") Integer maxStops) {
        
        logger.info("Searching routes from {} to {} on {} with max {} stops", 
                source, destination, travelDate, maxStops);
        
        if (source == null || source.trim().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        if (destination == null || destination.trim().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        if (source.equalsIgnoreCase(destination)) {
            return ResponseEntity.badRequest().build();
        }
        
        return bookingService.findAvailableRoutes(source, destination, travelDate, maxStops);
    }
    
    
    /**
     * Book a route with connections - Returns Payment Response
     */
    @PostMapping("/user/book/route")
    public ResponseEntity<PaymentResponseDTO> bookRouteWithConnections(
            @RequestBody BookingRequestDTO bookingRequest,
            BindingResult bindingResult,
            @RequestHeader("Authorization") String authHeader) {
        
        if (bindingResult.hasErrors()) {
            logger.warn("Validation errors in route booking request: {}", bindingResult.getAllErrors());
            PaymentResponseDTO errorResponse = new PaymentResponseDTO();
            errorResponse.setStatus("VALIDATION_ERROR");
            errorResponse.setMessage("Validation failed: " + bindingResult.getAllErrors().toString());
            return ResponseEntity.badRequest().body(errorResponse);
        }
        
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            logger.warn("Unauthorized access attempt - missing or invalid token");
            PaymentResponseDTO errorResponse = new PaymentResponseDTO();
            errorResponse.setStatus("UNAUTHORIZED");
            errorResponse.setMessage("Missing or invalid authorization token");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(errorResponse);
        }
        
        if (bookingRequest.getRouteId() == null || bookingRequest.getRouteId().trim().isEmpty()) {
            logger.warn("Route ID is required for route booking");
            PaymentResponseDTO errorResponse = new PaymentResponseDTO();
            errorResponse.setStatus("ROUTE_ID_REQUIRED");
            errorResponse.setMessage("Route ID is required for route booking");
            return ResponseEntity.badRequest().body(errorResponse);
        }
        
        String token = authHeader.substring(7);
        bookingRequest.setToken(token);
        
        logger.info("Route booking request received for {} using route ID: {}",
                bookingRequest.getName(), bookingRequest.getRouteId());
        
        bookingRequest.setIsRouteBooking(true);
        return bookingService.bookRouteWithConnections(bookingRequest);
    }
    
    /**
     * Get all bookings for the authenticated user
     */
    @GetMapping("/user/my-bookings")
    public ResponseEntity<List<BookingResponseDTO>> getMyBookings(
            @RequestHeader("Authorization") String authHeader) {
        
        logger.info("Request received to fetch user bookings");
        
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            logger.warn("Unauthorized access attempt - missing or invalid token");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        
        String token = authHeader.substring(7); // Remove "Bearer " prefix
        return bookingService.getUserBookings(token);
    }
    
    /**
     * Get booking by booking reference
     */
    @GetMapping("/user/booking/reference/{bookingReference}")
    public ResponseEntity<BookingResponseDTO> getBookingByReference(
            @PathVariable String bookingReference) {
        
        logger.info("Fetching booking details for reference: {}", bookingReference);
        
        if (bookingReference == null || bookingReference.trim().isEmpty()) {
            logger.warn("Booking reference is empty or null");
            return ResponseEntity.badRequest().build();
        }
        
        return bookingService.getBookingByReference(bookingReference);
    }
    
    /**
     * Get user's booking history with status filter
     */
    @GetMapping("/user/bookings/status/{status}")
    public ResponseEntity<List<BookingResponseDTO>> getBookingsByStatus(
            @PathVariable String status,
            @RequestHeader("Authorization") String authHeader) {
        
        logger.info("Fetching bookings with status: {}", status);
        
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            logger.warn("Unauthorized access attempt - missing or invalid token");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        
        String token = authHeader.substring(7);
        return bookingService.getUserBookingsByStatus(token, status);
    }
    
    /**
     * Get all bookings (Admin only)
     */
    @GetMapping("/admin/all")
    public ResponseEntity<List<BookingResponseDTO>> getAllBookings(
            @RequestHeader("Authorization") String authHeader) {
        
        logger.info("Admin request to fetch all bookings");
        
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        
        String token = authHeader.substring(7);
        return bookingService.getAllBookingsAdmin(token);
    }
    
    /**
     * Health check endpoint
     */
    @GetMapping("/health")
    public ResponseEntity<String> healthCheck() {
        return ResponseEntity.ok("Booking Service is running!");
    }
    
    /**
     * Get booking statistics for user
     */
    @GetMapping("/user/statistics")
    public ResponseEntity<?> getBookingStatistics(
            @RequestHeader("Authorization") String authHeader) {
        
        logger.info("Request received for booking statistics");
        
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        
        String token = authHeader.substring(7);
        return bookingService.getUserBookingStatistics(token);
    }
}
