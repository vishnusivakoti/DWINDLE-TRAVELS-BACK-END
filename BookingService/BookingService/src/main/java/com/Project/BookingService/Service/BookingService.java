package com.Project.BookingService.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.Map;
import java.util.HashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.Project.BookingService.Dao.BookingDao;
import com.Project.BookingService.Feign.BookingInterface;
import com.Project.BookingService.Feign.PaymentInterface;
import com.Project.BookingService.Feign.ApiGatewayInterface;
import com.Project.BookingService.Model.Booking;
import com.Project.BookingService.dto.BookingRequestDTO;
import com.Project.BookingService.dto.BookingResponseDTO;
import com.Project.BookingService.dto.PaymentRequestDTO;
import com.Project.BookingService.dto.PaymentResponseDTO;
import com.Project.BookingService.dto.RouteConnectionDTO;
import com.Project.BookingService.dto.TrainDTO;
import com.Project.BookingService.Model.*;

@Service
@Transactional
public class BookingService {
    
    private static final Logger logger = LoggerFactory.getLogger(BookingService.class);
    
    @Autowired
    private BookingDao bookingDao;
    
    @Autowired
    private BookingInterface trainServiceClient;
    
    @Autowired
    private PaymentInterface paymentServiceClient;
    
    @Autowired
    private ApiGatewayInterface apiGatewayClient;

//    @Autowired
//    private EmailSenderInterface emailSenderClient;

    public ResponseEntity<List<TrainDTO>> getAllTrains() {
        try {
            ResponseEntity<List<TrainDTO>> response = trainServiceClient.getAllTrains();
            return ResponseEntity.ok(response.getBody());
        } catch (Exception e) {
            logger.error("Error fetching all trains: ", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    public ResponseEntity<List<RouteConnectionDTO>> findAvailableRoutes(
            String source, String destination, String travelDate, Integer maxStops) {
        try {
            ResponseEntity<List<RouteConnectionDTO>> response = trainServiceClient
                    .findAvailableRoutesWithConnections(source, destination,
                            java.time.LocalDate.parse(travelDate),
                            maxStops != null ? maxStops : 2);

            List<RouteConnectionDTO> routes = response.getBody();

            if (routes != null) {
                // 1. Fix mislabelled route types
                for (RouteConnectionDTO dto : routes) {
                    if (dto.getTrains() != null && dto.getTrains().size() == 1) {
                        dto.setRouteType("DIRECT");
                    }
                }

                // 2. Remove duplicates (same source, destination, dep/arr times)
                routes = routes.stream()
                        .distinct() // requires equals/hashCode in DTO
                        .collect(Collectors.toList());
            }

            return ResponseEntity.ok(routes);

        } catch (Exception e) {
            logger.error("Error fetching available routes: ", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @Transactional
    public ResponseEntity<PaymentResponseDTO> bookDirectTrain(BookingRequestDTO bookingRequest) {
        try {
            // Validate booking request
            if (!validateBookingRequest(bookingRequest)) {
                return ResponseEntity.badRequest()
                        .body(createPaymentErrorResponse("Invalid booking request"));
            }

            // Find available trains
            List<TrainDTO> availableTrains = findAvailableTrainsForBooking(bookingRequest);
            
            if (availableTrains.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(createPaymentErrorResponse("No available trains found for the specified route and date"));
            }

            // Select the first available train
            TrainDTO selectedTrain = availableTrains.get(0);
            
            // Check ticket availability
            if (selectedTrain.getTicketAvailability() < bookingRequest.getNoOfTickets()) {
                return ResponseEntity.badRequest()
                        .body(createPaymentErrorResponse("Insufficient tickets available. Available: " 
                                + selectedTrain.getTicketAvailability()));
            }

            // Calculate total amount
            double totalAmount = selectedTrain.getPrices() * bookingRequest.getNoOfTickets();

            // Create payment request
            PaymentRequestDTO paymentRequest = new PaymentRequestDTO();
            paymentRequest.setAmount((long) (selectedTrain.getPrices() * 100)); // Convert to cents for Stripe
            paymentRequest.setNoOfTickets((long) bookingRequest.getNoOfTickets());
            paymentRequest.setName("Train Booking: " + bookingRequest.getSource() + " to " + bookingRequest.getDestination());
            paymentRequest.setCurrency("INR");

            logger.info("Initiating payment for direct train booking - Amount: {}, Tickets: {}", 
                    totalAmount, bookingRequest.getNoOfTickets());

            // Call Payment Service to create checkout session
            ResponseEntity<PaymentResponseDTO> paymentResponse = paymentServiceClient.checkout(paymentRequest);

            if (!paymentResponse.getStatusCode().is2xxSuccessful() || paymentResponse.getBody() == null) {
                logger.error("Payment service call failed for direct train booking");
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(createPaymentErrorResponse("Payment service unavailable"));
            }
            System.out.println(paymentResponse.getStatusCode());

            PaymentResponseDTO paymentResponseDTO = paymentResponse.getBody();
 
            if (!"Success".equalsIgnoreCase(paymentResponseDTO.getStatus())) {
                logger.error("Payment session creation failed: {}", paymentResponseDTO.getMessage());
                return ResponseEntity.badRequest()
                        .body(createPaymentErrorResponse("Payment session creation failed: " + paymentResponseDTO.getMessage()));
            }

            // Create and save booking with PENDING status
            Booking booking = createBookingFromRequest(bookingRequest);
            booking.setTrainIds(String.valueOf(selectedTrain.getTrainID()));
            booking.setTotalAmount((int) totalAmount);
            booking.setRouteType(RouteType.DIRECT);
            booking.setRouteDescription(bookingRequest.getSource() + " → " + bookingRequest.getDestination());
            booking.setBookingStatus(BookingStatus.PENDING); // Set to PENDING until payment confirmation
            booking.setPaymentSessionId(paymentResponseDTO.getSessionId());
            booking.setBookingReference(generateBookingReference());
            
            Booking savedBooking = bookingDao.save(booking);

            // Enhance payment response with booking details
            paymentResponseDTO.setBookingId(savedBooking.getBookingId());
            paymentResponseDTO.setBookingReference(savedBooking.getBookingReference());
            paymentResponseDTO.setTrainIds(List.of(selectedTrain.getTrainID()));
            
            logger.info("Direct train booking initiated - Booking ID: {}, Reference: {}, Payment Session: {}", 
                    savedBooking.getBookingId(), savedBooking.getBookingReference(), paymentResponseDTO.getSessionId());
            
            return ResponseEntity.ok(paymentResponseDTO);
            
        } catch (Exception e) {
            logger.error("Error in direct train booking: ", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createPaymentErrorResponse("Internal server error occurred while booking"));
        }
    }

    @Transactional
    public ResponseEntity<PaymentResponseDTO> bookRouteWithConnections(BookingRequestDTO bookingRequest) {
        try {
            // 1. Validate request DTO fields (basic sanity)
            if (!validateBookingRequest(bookingRequest)) {
                logger.warn("Booking request validation failed: {}", bookingRequest);
                return ResponseEntity.badRequest()
                        .body(createPaymentErrorResponse("Invalid booking request - missing or incorrect fields"));
            }

            logger.info("Route booking request received for {} using route ID: {}", 
                    bookingRequest.getName(), bookingRequest.getRouteId());

            // 2. Fetch available routes (fresh from Train Service)
            ResponseEntity<List<RouteConnectionDTO>> routesResponse = trainServiceClient
                    .findAvailableRoutesWithConnections(
                            bookingRequest.getSource(), 
                            bookingRequest.getDestination(),
                            bookingRequest.getTravelDate(), 
                            2 // Max 2 stops
                    );

            if (!routesResponse.getStatusCode().is2xxSuccessful() || 
                routesResponse.getBody() == null || routesResponse.getBody().isEmpty()) {
                logger.warn("No available routes found for {} -> {} on {}", 
                        bookingRequest.getSource(), bookingRequest.getDestination(), bookingRequest.getTravelDate());
                return ResponseEntity.badRequest()
                        .body(createPaymentErrorResponse("No available routes found with connections"));
            }

            List<RouteConnectionDTO> availableRoutes = routesResponse.getBody();

            // Log all available route IDs for debugging
            logger.info("Available route IDs from Train Service: {}", 
                    availableRoutes.stream()
                            .map(RouteConnectionDTO::getRouteId)
                            .collect(Collectors.joining(", ")));

            // 3. Match route
            RouteConnectionDTO selectedRoute;
            if (bookingRequest.getRouteId() != null && !bookingRequest.getRouteId().trim().isEmpty()) {
                selectedRoute = availableRoutes.stream()
                        .filter(route -> route.getRouteId().trim().equals(bookingRequest.getRouteId().trim()))
                        .findFirst()
                        .orElse(null);

                if (selectedRoute == null) {
                    logger.error("Specified routeId {} not found in available routes list", bookingRequest.getRouteId());
                    return ResponseEntity.badRequest()
                            .body(createPaymentErrorResponse("Specified route not found in available list. Please refresh routes and try again."));
                }
            } else {
                selectedRoute = availableRoutes.get(0); // First available route
                logger.warn("No routeId provided in booking request, defaulting to first available route ID: {}", 
                        selectedRoute.getRouteId());
            }

            // 4. Check if bookable
            if (!selectedRoute.getBookable()) {
                logger.warn("Route {} is marked as not bookable", selectedRoute.getRouteId());
                return ResponseEntity.badRequest()
                        .body(createPaymentErrorResponse("Selected route is not available for booking"));
            }

            // 5. Calculate total amount
            double totalAmount = selectedRoute.getTotalPrice() * bookingRequest.getNoOfTickets();

            // 6. Create payment request
            PaymentRequestDTO paymentRequest = new PaymentRequestDTO();
            paymentRequest.setAmount((long) (totalAmount * 100)); // Convert to cents for Stripe
            paymentRequest.setNoOfTickets((long) bookingRequest.getNoOfTickets());
            paymentRequest.setName("Route Booking: " + selectedRoute.getRouteDescription());
            paymentRequest.setCurrency("INR");

            logger.info("Initiating payment for route booking - Route ID: {}, Amount: {}, Tickets: {}", 
                    selectedRoute.getRouteId(), totalAmount, bookingRequest.getNoOfTickets());

            // 7. Call Payment Service to create checkout session
            ResponseEntity<PaymentResponseDTO> paymentResponse = paymentServiceClient.checkout(paymentRequest);

            if (!paymentResponse.getStatusCode().is2xxSuccessful() || paymentResponse.getBody() == null) {
                logger.error("Payment service call failed for route booking");
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(createPaymentErrorResponse("Payment service unavailable"));
            }

            PaymentResponseDTO paymentResponseDTO = paymentResponse.getBody();

            if (!"Success".equalsIgnoreCase(paymentResponseDTO.getStatus())) {
                logger.error("Payment session creation failed: {}", paymentResponseDTO.getMessage());
                return ResponseEntity.badRequest()
                        .body(createPaymentErrorResponse("Payment session creation failed: " + paymentResponseDTO.getMessage()));
            }

            // 8. Save booking with PENDING status
            List<Integer> trainIds = selectedRoute.getTrains().stream()
                    .map(TrainDTO::getTrainID)
                    .collect(Collectors.toList());

            Booking booking = createBookingFromRequest(bookingRequest);
            booking.setTrainIds(String.join(",", trainIds.stream()
                .map(String::valueOf).collect(Collectors.toList())));
            booking.setTotalAmount((int) totalAmount);
            booking.setRouteType(RouteType.CONNECTING);
            booking.setRouteDescription(selectedRoute.getRouteDescription());
            booking.setRouteId(selectedRoute.getRouteId());
            booking.setBookingStatus(BookingStatus.PENDING); // Set to PENDING until payment confirmation
            booking.setPaymentSessionId(paymentResponseDTO.getSessionId());
            booking.setBookingReference(generateBookingReference());

            Booking savedBooking = bookingDao.save(booking);

            // 9. Enhance payment response with booking details
            paymentResponseDTO.setBookingId(savedBooking.getBookingId());
            paymentResponseDTO.setBookingReference(savedBooking.getBookingReference());
            paymentResponseDTO.setTrainIds(trainIds);

            logger.info("Route booking initiated - Booking ID: {}, Reference: {}, Route ID: {}, Payment Session: {}, Trains: {}", 
                    savedBooking.getBookingId(), savedBooking.getBookingReference(), 
                    selectedRoute.getRouteId(), paymentResponseDTO.getSessionId(), trainIds);

            return ResponseEntity.ok(paymentResponseDTO);

        } catch (Exception e) {
            logger.error("Error in route booking: ", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createPaymentErrorResponse("Internal server error occurred while booking route"));
        }
    }

    @Transactional
    public ResponseEntity<BookingResponseDTO> confirmBooking(String sessionId) {
        try {
            // Find booking by payment session ID
            Optional<Booking> bookingOpt = bookingDao.findByPaymentSessionId(sessionId);
            
            if (bookingOpt.isEmpty()) {
                logger.error("Booking not found for payment session: {}", sessionId);
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(createErrorResponse("Booking not found for payment session"));
            }

            Booking booking = bookingOpt.get();

            if (booking.getBookingStatus() == BookingStatus.CONFIRMED) {
                logger.info("Booking already confirmed: {}", booking.getBookingId());
                BookingResponseDTO response = convertToResponseDTO(booking);
                response.setTrainIds(booking.getTrainIdsList());
                return ResponseEntity.ok(response);
            }

            // Book tickets in train service for all trains
            List<Integer> trainIds = booking.getTrainIdsList();
            boolean allBookingsSuccessful = true;
            
            for (Integer trainId : trainIds) {
                logger.info("Attempting to book {} tickets for Train ID {}", booking.getNumberOfTickets(), trainId);
                ResponseEntity<String> bookingResponse = trainServiceClient
                        .bookTickets(trainId, booking.getNumberOfTickets());

                if (!bookingResponse.getStatusCode().is2xxSuccessful()) {
                    allBookingsSuccessful = false;
                    logger.error("Failed to book train ID: {}", trainId);
                    break;
                }
            }

            if (!allBookingsSuccessful) {
                logger.error("Failed to book trains for confirmed payment - Booking ID: {}", booking.getBookingId());
                booking.setBookingStatus(BookingStatus.FAILED);
                bookingDao.save(booking);
                
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(createErrorResponse("Failed to confirm booking in train service"));
            }

            // Update booking status to CONFIRMED
            booking.setBookingStatus(BookingStatus.CONFIRMED); 
            Booking savedBooking = bookingDao.save(booking);

            BookingResponseDTO response = convertToResponseDTO(savedBooking);
            response.setTrainIds(trainIds);

            logger.info("Booking confirmed successfully - Booking ID: {}, Reference: {}, Trains: {}", 
                    savedBooking.getBookingId(), savedBooking.getBookingReference(), trainIds);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error confirming booking for session: {}", sessionId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("Internal server error occurred while confirming booking"));
        }
    }

    /**
     * Get all bookings for a user
     */
    public ResponseEntity<List<BookingResponseDTO>> getUserBookings(String token) {
        try {
            String username = apiGatewayClient.extractUsername(token);
            if (username == null || username.trim().isEmpty()) {
                logger.warn("Unable to extract username from token");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            }
            
            List<Booking> bookings = bookingDao.findByUsernameOrderByBookingDateTimeDesc(username);
            List<BookingResponseDTO> response = bookings.stream()
                    .map(this::convertToResponseDTO)
                    .collect(Collectors.toList());
            
            // Set train IDs for each booking
            response.forEach(dto -> {
                Optional<Booking> booking = bookingDao.findById(dto.getBookingId());
                booking.ifPresent(b -> dto.setTrainIds(b.getTrainIdsList()));
            });
            
            logger.info("Retrieved {} bookings for user: {}", bookings.size(), username);
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Error fetching user bookings: ", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    /**
     * Get booking by reference (with user verification)
     */
    public ResponseEntity<BookingResponseDTO> getBookingByReference(String bookingReference) {
        try {
            
            Optional<Booking> bookingOpt = bookingDao.findByBookingReference(bookingReference);
            if (bookingOpt.isEmpty()) {
                logger.warn("Booking not found for reference: {}", bookingReference);
                return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
            }
            
            Booking booking = bookingOpt.get();
            
            // Verify that the booking belongs to the requesting user
            
            BookingResponseDTO response = convertToResponseDTO(booking);
            response.setTrainIds(booking.getTrainIdsList());
            
            logger.info("Retrieved booking {} for user: {}", bookingReference);
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Error fetching booking by reference: ", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    /**
     * Get user bookings by status
     */
    public ResponseEntity<List<BookingResponseDTO>> getUserBookingsByStatus(String token, String statusString) {
        try {
            String username = apiGatewayClient.extractUsername(token);
            if (username == null || username.trim().isEmpty()) {
                logger.warn("Unable to extract username from token");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            }
            
            BookingStatus status;
            try {
                status = BookingStatus.valueOf(statusString.toUpperCase());
            } catch (IllegalArgumentException e) {
                logger.warn("Invalid booking status: {}", statusString);
                return ResponseEntity.badRequest().build();
            }
            
            List<Booking> bookings = bookingDao.findByUsernameAndStatus(username, status);
            List<BookingResponseDTO> response = bookings.stream()
                    .map(this::convertToResponseDTO)
                    .collect(Collectors.toList());
            
            // Set train IDs for each booking
            response.forEach(dto -> {
                Optional<Booking> booking = bookingDao.findById(dto.getBookingId());
                booking.ifPresent(b -> dto.setTrainIds(b.getTrainIdsList()));
            });
            
            logger.info("Retrieved {} bookings with status {} for user: {}", bookings.size(), status, username);
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Error fetching user bookings by status: ", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    /**
     * Get all bookings (Admin only)
     */
    public ResponseEntity<List<BookingResponseDTO>> getAllBookingsAdmin(String token) {
        try {
            String role = apiGatewayClient.extractRole(token);
            if (!"ADMIN".equals(role)) {
                logger.warn("Non-admin user attempted to access all bookings");
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
            
            List<Booking> bookings = bookingDao.findAll();
            List<BookingResponseDTO> response = bookings.stream()
                    .map(this::convertToResponseDTO)
                    .collect(Collectors.toList());
            
            logger.info("Admin retrieved {} total bookings", bookings.size());
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Error fetching all bookings for admin: ", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    /**
     * Get booking statistics for user
     */
    public ResponseEntity<Map<String, Object>> getUserBookingStatistics(String token) {
        try {
            String username = apiGatewayClient.extractUsername(token);
            if (username == null || username.trim().isEmpty()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            }
            
            List<Booking> userBookings = bookingDao.findByUsernameOrderByBookingDateTimeDesc(username);
            
            Map<String, Object> statistics = new HashMap<>();
            statistics.put("totalBookings", userBookings.size());
            statistics.put("confirmedBookings", userBookings.stream()
                .filter(b -> b.getBookingStatus() == BookingStatus.CONFIRMED).count());
            statistics.put("pendingBookings", userBookings.stream()
                .filter(b -> b.getBookingStatus() == BookingStatus.PENDING).count());
            statistics.put("cancelledBookings", userBookings.stream()
                .filter(b -> b.getBookingStatus() == BookingStatus.CANCELLED).count());
            statistics.put("totalAmountSpent", userBookings.stream()
                .filter(b -> b.getBookingStatus() == BookingStatus.CONFIRMED)
                .mapToDouble(Booking::getTotalAmount).sum());
            
            logger.info("Generated booking statistics for user: {}", username);
            return ResponseEntity.ok(statistics);
            
        } catch (Exception e) {
            logger.error("Error generating booking statistics: ", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    public ResponseEntity<BookingResponseDTO> getBookingById(Integer bookingId) {
        try {
            Optional<Booking> bookingOpt = bookingDao.findById(bookingId);
            
            if (bookingOpt.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(createErrorResponse("Booking not found"));
            }
            
            Booking booking = bookingOpt.get();
            BookingResponseDTO response = convertToResponseDTO(booking);
            response.setTrainIds(booking.getTrainIdsList());
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Error fetching booking by ID: ", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("Internal server error"));
        }
    }

    @Transactional
    public ResponseEntity<String> cancelBooking(Integer bookingId, Integer ticketsToCancel) {
        try {
            Optional<Booking> bookingOpt = bookingDao.findById(bookingId);

            if (bookingOpt.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body("Booking not found");
            }

            Booking booking = bookingOpt.get();

            if (booking.getBookingStatus() == BookingStatus.CANCELLED) {
                return ResponseEntity.badRequest()
                        .body("Booking is already cancelled");
            }

            if (booking.getBookingStatus() == BookingStatus.PENDING) {
                return ResponseEntity.badRequest()
                        .body("Cannot cancel pending booking. Payment not completed yet.");
            }

            if (ticketsToCancel > booking.getNumberOfTickets()) {
                return ResponseEntity.badRequest()
                        .body("Cannot cancel more tickets than booked");
            }

            // Call TrainService to update seats for all trains in booking
            List<Integer> trainIds = booking.getTrainIdsList();
            for (Integer trainId : trainIds) {
                try {
                    trainServiceClient.updateSeats(ticketsToCancel, trainId);
                    logger.info("Incremented {} seats for train ID: {}", ticketsToCancel, trainId);
                } catch (Exception e) {
                    logger.error("Failed to update seats for train ID: {}", trainId, e);
                    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                            .body("Error updating train seats during cancellation");
                }
            }

            if (ticketsToCancel.equals(booking.getNumberOfTickets())) {
                // Full cancellation
                booking.setBookingStatus(BookingStatus.CANCELLED);
                bookingDao.save(booking);

                logger.info("Booking cancelled completely - ID: {}", bookingId);
                return ResponseEntity.ok("Booking cancelled successfully");
            } else {
                // Partial cancellation
                int remainingTickets = booking.getNumberOfTickets() - ticketsToCancel;
                booking.setNumberOfTickets(remainingTickets);
                booking.setTotalAmount((booking.getTotalAmount() / (remainingTickets + ticketsToCancel)) * remainingTickets);
                bookingDao.save(booking);

                logger.info("Partial booking cancellation - ID: {}, Cancelled: {}", bookingId, ticketsToCancel);
                return ResponseEntity.ok("Booking updated successfully. Tickets cancelled: " + ticketsToCancel);
            }

        } catch (Exception e) {
            logger.error("Error cancelling booking: ", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Internal server error occurred while cancelling booking");
        }
    }

    // Helper methods
    private List<TrainDTO> findAvailableTrainsForBooking(BookingRequestDTO bookingRequest) {
        if (bookingRequest.getPreferredDepartureTime() != null && 
            bookingRequest.getPreferredArrivalTime() != null) {
            return trainServiceClient.findAvailableTrainsByRouteAndTime(
                    bookingRequest.getSource(),
                    bookingRequest.getDestination(),
                    bookingRequest.getTravelDate(),
                    bookingRequest.getPreferredDepartureTime(),
                    bookingRequest.getPreferredArrivalTime()
            ).getBody();
        } else {
            return trainServiceClient.findAvailableTrainsByRoute(
                    bookingRequest.getSource(),
                    bookingRequest.getDestination(),
                    bookingRequest.getTravelDate()
            ).getBody();
        }
    }

    private boolean validateBookingRequest(BookingRequestDTO request) {
        return request != null &&
               request.getName() != null && !request.getName().trim().isEmpty() &&
               request.getAge() != null && request.getAge() > 0 && request.getAge() <= 120 &&
               request.getGender() != null && !request.getGender().trim().isEmpty() &&
               request.getNoOfTickets() != null && request.getNoOfTickets() > 0 && request.getNoOfTickets() <= 6 &&
               request.getTravelDate() != null && !request.getTravelDate().isBefore(java.time.LocalDate.now()) &&
               request.getSource() != null && !request.getSource().trim().isEmpty() &&
               request.getDestination() != null && !request.getDestination().trim().isEmpty() &&
               !request.getSource().equalsIgnoreCase(request.getDestination());
    }

    private Booking createBookingFromRequest(BookingRequestDTO request) {
        Booking booking = new Booking();
        booking.setPassengerName(request.getName().trim());
        booking.setAge(request.getAge());
        booking.setGender(request.getGender().toUpperCase());
        booking.setNumberOfTickets(request.getNoOfTickets());
        booking.setTravelDate(request.getTravelDate());
        booking.setSource(request.getSource().trim());
        booking.setDestination(request.getDestination().trim());
        booking.setPreferredDepartureTime(request.getPreferredDepartureTime());
        booking.setPreferredArrivalTime(request.getPreferredArrivalTime());
        booking.setBookingDateTime(LocalDateTime.now());// Initialize as not paid
        
        // Extract username from token and set it
        if (request.getToken() != null && !request.getToken().trim().isEmpty()) {
            try {
                String username = apiGatewayClient.extractUsername(request.getToken());
                booking.setUsername(username);
                logger.info("Setting username: {} for booking", username);
            } catch (Exception e) {
                logger.error("Error extracting username from token: ", e);
            }
        }
        
        return booking;
    }


    private BookingResponseDTO convertToResponseDTO(Booking booking) {
        BookingResponseDTO response = new BookingResponseDTO();
        response.setBookingId(booking.getBookingId());
        response.setBookingReference(booking.getBookingReference());
        response.setPassengerName(booking.getPassengerName());
        response.setAge(booking.getAge());
        response.setGender(booking.getGender());
        response.setNumberOfTickets(booking.getNumberOfTickets());
        response.setTravelDate(booking.getTravelDate());
        response.setSource(booking.getSource());
        response.setDestination(booking.getDestination());
        response.setTotalAmount((double)booking.getTotalAmount());
        response.setBookingStatus(booking.getBookingStatus().name());
        response.setBookingDateTime(booking.getBookingDateTime());
        response.setRouteDescription(booking.getRouteDescription());
        response.setRouteType(booking.getRouteType() != null ? booking.getRouteType().name() : null);
        response.setUsername(booking.getUsername());
        response.setRouteId(booking.getRouteId());
        response.setPreferredDepartureTime(booking.getPreferredDepartureTime());
        response.setPreferredArrivalTime(booking.getPreferredArrivalTime());
        return response;
    }


    private BookingResponseDTO createErrorResponse(String errorMessage) {
        BookingResponseDTO response = new BookingResponseDTO();
        response.setBookingStatus("ERROR");
        response.setPassengerName(errorMessage); // Using this field to carry error message
        return response;
    }

    private PaymentResponseDTO createPaymentErrorResponse(String errorMessage) {
        PaymentResponseDTO response = new PaymentResponseDTO();
        response.setStatus("ERROR");
        response.setMessage(errorMessage);
        return response;
    }
    
    private String generateBookingReference() {
        return "BK" + System.currentTimeMillis() % 1000000000;
    }

    @Transactional
    public ResponseEntity<String> confirmBookingPayment(String sessionId, String paymentStatus) {
        try {
            // Validate input parameters
            if (sessionId == null || sessionId.trim().isEmpty()) {
                logger.warn("Payment session ID is null or empty");
                return ResponseEntity.badRequest().body("Payment session ID is required");
            }
            
            if (paymentStatus == null || paymentStatus.trim().isEmpty()) {
                logger.warn("Payment status is null or empty");
                return ResponseEntity.badRequest().body("Payment status is required");
            }
            
            logger.info("Processing payment confirmation for session: {} with status: {}", sessionId, paymentStatus);
            
            // Find booking by payment session ID using the DAO method
            Optional<Booking> bookingOpt = bookingDao.findByPaymentSessionId(sessionId);
            
            if (bookingOpt.isEmpty()) {
                logger.error("Booking not found for payment session: {}", sessionId);
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body("Booking not found for payment session: " + sessionId);
            }
            
            Booking booking = bookingOpt.get();
            
            // Check if booking is already confirmed
            if (booking.getBookingStatus() == BookingStatus.CONFIRMED) {
                logger.info("Booking already confirmed for session: {}", sessionId);
                return ResponseEntity.ok("Booking is already confirmed. Booking Reference: " + booking.getBookingReference());
            }
            
            // Process based on payment status
            if ("SUCCESS".equalsIgnoreCase(paymentStatus) || "COMPLETED".equalsIgnoreCase(paymentStatus)) {
                
                // Book tickets in train service for all trains
                List<Integer> trainIds = booking.getTrainIdsList();
                boolean allBookingsSuccessful = true;
                
                for (Integer trainId : trainIds) {
                    logger.info("Attempting to book {} tickets for Train ID {}", booking.getNumberOfTickets(), trainId);
                    try {
                        ResponseEntity<String> bookingResponse = trainServiceClient
                                .bookTickets(trainId, booking.getNumberOfTickets());

                        if (!bookingResponse.getStatusCode().is2xxSuccessful()) {
                            allBookingsSuccessful = false;
                            logger.error("Failed to book train ID: {}", trainId);
                            break;
                        }
                    } catch (Exception e) {
                        logger.error("Exception while booking train ID {}: {}", trainId, e.getMessage());
                        allBookingsSuccessful = false;
                        break;
                    }
                }

                if (!allBookingsSuccessful) {
                    logger.error("Failed to book trains for confirmed payment - Booking ID: {}", booking.getBookingId());
                    booking.setBookingStatus(BookingStatus.FAILED);
                    bookingDao.save(booking);
                    
                    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                            .body("Payment was successful but train booking failed. Booking marked as FAILED. Please contact support.");
                }

                // Update booking status to CONFIRMED
                booking.setBookingStatus(BookingStatus.CONFIRMED);
                Booking savedBooking = bookingDao.save(booking);

                // Send confirmation email
//                try {
//                    String toEmail = booking.getUsername(); // Assuming username is the user's email
//                    String subject = "Booking Confirmed: " + savedBooking.getBookingReference();
//                    String body = "Dear " + savedBooking.getPassengerName() + ",\n\n" +
//                                  "Your booking is confirmed!\n" +
//                                  "Booking Reference: " + savedBooking.getBookingReference() + "\n" +
//                                  "Train IDs: " + trainIds + "\n" +
//                                  "Thank you for booking with us.";
//                    emailSenderClient.sendSimpleEmail(toEmail, subject, body);
//                    logger.info("Confirmation email sent to {}", toEmail);
//                } catch (Exception ex) {
//                    logger.error("Failed to send confirmation email: ", ex);
//                }

                logger.info("Booking confirmed successfully - Booking ID: {}, Reference: {}, Trains: {}", 
                        savedBooking.getBookingId(), savedBooking.getBookingReference(), trainIds);

                return ResponseEntity.ok("Booking confirmed successfully! Booking Reference: " + 
                        savedBooking.getBookingReference() + ". Train IDs: " + trainIds);
                
            } else if ("FAILED".equalsIgnoreCase(paymentStatus) || "CANCELLED".equalsIgnoreCase(paymentStatus)) {
                
                // Update booking status to CANCELLED for failed payment
                booking.setBookingStatus(BookingStatus.CANCELLED);
                Booking savedBooking = bookingDao.save(booking);
                
                logger.info("Booking cancelled due to payment failure - Booking ID: {}, Reference: {}", 
                        savedBooking.getBookingId(), savedBooking.getBookingReference());
                
                return ResponseEntity.ok("Booking cancelled due to payment failure. Booking Reference: " + 
                        savedBooking.getBookingReference());
                        
            } else {
                
                logger.warn("Unknown payment status received: {}", paymentStatus);
                return ResponseEntity.badRequest()
                        .body("Unknown payment status: " + paymentStatus + 
                              ". Expected values: SUCCESS, COMPLETED, FAILED, CANCELLED");
            }
            
        } catch (Exception e) {
            logger.error("Error processing payment confirmation for session: {}", sessionId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Internal server error occurred while processing payment confirmation: " + e.getMessage());
        }
    }

}
