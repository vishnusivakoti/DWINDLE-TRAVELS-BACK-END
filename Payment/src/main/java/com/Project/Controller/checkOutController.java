package com.Project.Controller;
import com.Project.Service.StripeService;
import com.Project.dto.BookingRequest;
import com.Project.dto.StripeResponse;
import com.Project.feign.BookingServiceClient;
import com.stripe.model.checkout.Session;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.view.RedirectView;

@RestController
@RequestMapping("/payment")
public class checkOutController {

    @Autowired
    private StripeService stripeService;
    
    private static final Logger logger = LoggerFactory.getLogger(checkOutController.class);


    public checkOutController(StripeService stripeService) {
        this.stripeService = stripeService;
    }

    @PostMapping("/checkout")
    public StripeResponse checkoutProducts(@RequestBody BookingRequest productRequest) {
        return stripeService.checkoutProducts(productRequest);
    }
    
    @GetMapping("/Hello")
    public String Hello() {
        return "Hello";
    }

    // UPDATED: Success URL handler - Redirect to React app on port 5173
    @Autowired
    private BookingServiceClient bookingServiceClient;

    @GetMapping("/success")
    public RedirectView handlePaymentSuccess(@RequestParam("sessionId") String sessionId) {
        try {
            Session session = Session.retrieve(sessionId);
            
            // Verify payment status
            if ("complete".equals(session.getPaymentStatus()) || "paid".equals(session.getPaymentStatus())) {
                
                // Call Booking service to confirm the booking
                try {
                    ResponseEntity<String> bookingConfirmation = bookingServiceClient
                            .confirmBookingPayment(sessionId, "COMPLETED");
                    
                    if (bookingConfirmation.getStatusCode().is2xxSuccessful()) {
                        logger.info("Booking confirmed successfully for session: {}", sessionId);
                    } else {
                        logger.error("Failed to confirm booking for session: {}", sessionId);
                    }
                } catch (Exception e) {
                    logger.error("Error calling booking service for session: {}", sessionId, e);
                    // Continue with redirect even if booking confirmation fails
                }
                
                // Redirect to React app success page
                String reactAppUrl = "http://localhost:5173/payment/success?sessionId=" + sessionId;
                return new RedirectView(reactAppUrl);
                
            } else {
                // Payment not successful
                String reactAppUrl = "http://localhost:5173/payment/cancel";
                return new RedirectView(reactAppUrl);
            }
            
        } catch (Exception e) {
            // On error, redirect to error page
            String reactAppUrl = "http://localhost:5173/payment/error?message=" + e.getMessage();
            return new RedirectView(reactAppUrl);
        }
    }

    

    // UPDATED: Cancel URL handler - Redirect to React app on port 5173
    @GetMapping("/cancel")
    public RedirectView handlePaymentCancel() {
        String reactAppUrl = "http://localhost:5173/payment/cancel";
        return new RedirectView(reactAppUrl);
    }
}
