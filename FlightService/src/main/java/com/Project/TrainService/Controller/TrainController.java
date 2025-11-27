package com.Project.TrainService.Controller;

import com.Project.TrainService.dto.RouteConnectionDTO;
import com.Project.TrainService.dto.RouteDTO;
import com.Project.TrainService.dto.TrainDTO;
import com.Project.TrainService.service.TrainService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/train")
public class TrainController {

    @Autowired
    private TrainService trainService;

    @PostMapping("/add/train")
    public ResponseEntity<TrainDTO> createTrain(@Valid @RequestBody TrainDTO trainDTO) {
        TrainDTO createdTrain = trainService.createTrain(trainDTO);
        return new ResponseEntity<>(createdTrain, HttpStatus.CREATED);
    }

    @GetMapping("user/getById/{id}")
    public ResponseEntity<TrainDTO> getTrainById(@PathVariable Integer id) {
        TrainDTO train = trainService.getTrainById(id);
        return ResponseEntity.ok(train);
    }

    @GetMapping("/getAllTrains")
    public ResponseEntity<List<TrainDTO>> getAllTrains() {
        List<TrainDTO> trains = trainService.getAllTrains();
        return ResponseEntity.ok(trains);
    }

    @PutMapping("/updateById/{id}")
    public ResponseEntity<TrainDTO> updateTrain(@PathVariable Integer id, @Valid @RequestBody TrainDTO trainDTO) {
        TrainDTO updatedTrain = trainService.updateTrain(id, trainDTO);
        return ResponseEntity.ok(updatedTrain);
    }

    @DeleteMapping("/deleteById/{id}")
    public ResponseEntity<Void> deleteTrain(@PathVariable Integer id) {
        trainService.deleteTrain(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/findTrains")
    public ResponseEntity<List<TrainDTO>> findTrainsByRoute(
            @RequestParam String source,
            @RequestParam String destination,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate travelDate) {
        List<TrainDTO> trains = trainService.findTrainsByRoute(source, destination, travelDate);
        return ResponseEntity.ok(trains);
    }

    @PutMapping("/update/seates/{noofseates}/{trainno}")
    public String UpdateSeater(@PathVariable int noofseates , @PathVariable int trainno){
    	trainService.Updateseats(noofseates,trainno);
    	return "Added Sucessfully";
    }


    @GetMapping("/user/findTrains/available")
    public ResponseEntity<List<TrainDTO>> findAvailableTrainsByRoute(
            @RequestParam String source,
            @RequestParam String destination,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate travelDate) {
        List<TrainDTO> trains = trainService.findAvailableTrainsByRoute(source, destination, travelDate);
        return ResponseEntity.ok(trains);
    }

    // Special endpoint for finding routes with connections using BFS
    @GetMapping("user/routes/connections")
    public ResponseEntity<List<RouteDTO>> findRoutesWithConnections(
            @RequestParam String source,
            @RequestParam String destination,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate travelDate,
            @RequestParam(defaultValue = "2") int maxStops) {
        
        if (maxStops > 3) {
            maxStops = 3; // Limit to prevent excessive computation
        }
        
        List<RouteDTO> routes = trainService.findRoutesWithConnections(source, destination, travelDate, maxStops);
        return ResponseEntity.ok(routes);
    }

    @GetMapping("/source/{source}")
    public ResponseEntity<List<TrainDTO>> findTrainsBySource(@PathVariable String source) {
        List<TrainDTO> trains = trainService.findTrainsBySource(source);
        return ResponseEntity.ok(trains);
    }

    @GetMapping("/destination/{destination}")
    public ResponseEntity<List<TrainDTO>> findTrainsByDestination(@PathVariable String destination) {
        List<TrainDTO> trains = trainService.findTrainsByDestination(destination);
        return ResponseEntity.ok(trains);
    }

    @GetMapping("/date/{date}")
    public ResponseEntity<List<TrainDTO>> findTrainsByDate(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        List<TrainDTO> trains = trainService.findTrainsByDate(date);
        return ResponseEntity.ok(trains);
    }

    @PutMapping("/{id}/book")
    public ResponseEntity<String> bookTickets(@PathVariable Integer id, @RequestParam int tickets) {
        if (tickets <= 0) {
            return ResponseEntity.badRequest().body("Number of tickets must be positive");
        }
        
        boolean success = trainService.updateTicketAvailability(id, tickets);
        if (success) {
            return ResponseEntity.ok("Tickets booked successfully");
        } else {
            return ResponseEntity.badRequest().body("Insufficient tickets available");
        }
    }
    @GetMapping("/findTrains/available/time")
    public ResponseEntity<List<TrainDTO>> findAvailableTrainsByRouteAndTime(
            @RequestParam String source,
            @RequestParam String destination,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate travelDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime) {
        
        List<TrainDTO> trains = trainService.findAvailableTrainsByRouteAndTime(
                source, destination, travelDate, startTime, endTime);
        return ResponseEntity.ok(trains);
    }

    /**
     * Book multiple trains (for route connections)
     */
    @PostMapping("/book/multiple")
    public ResponseEntity<String> bookMultipleTrains(@RequestBody List<BookingRequest> bookingRequests) {
        try {
            boolean allSuccessful = true;
            StringBuilder result = new StringBuilder();
            
            for (BookingRequest request : bookingRequests) {
                if (request.getTrainId() == null || request.getTickets() == null || request.getTickets() <= 0) {
                    allSuccessful = false;
                    result.append("Invalid request for train ID: ").append(request.getTrainId()).append("; ");
                    continue;
                }
                
                boolean success = trainService.bookTicketsAndUpdateAvailability(request.getTrainId(), request.getTickets());
                if (!success) {
                    allSuccessful = false;
                    result.append("Failed to book train ID: ").append(request.getTrainId()).append("; ");
                } else {
                    result.append("Booked train ID: ").append(request.getTrainId()).append(" successfully; ");
                }
            }
            
            if (allSuccessful) {
                return ResponseEntity.ok("All trains booked successfully");
            } else {
                return ResponseEntity.badRequest().body("Partial booking failure: " + result.toString());
            }
            
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error occurred while booking multiple trains");
        }
    }

    /**
     * Get available routes with connections for booking
     */
    @GetMapping("/routes/connections/available")
    public ResponseEntity<List<RouteConnectionDTO>> findAvailableRoutesWithConnections(
            @RequestParam String source,
            @RequestParam String destination,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate travelDate,
            @RequestParam(defaultValue = "2") int maxStops) {
        
        if (maxStops > 3) {
            maxStops = 3; // Limit to prevent excessive computation
        }
        
        List<RouteConnectionDTO> routes = trainService.findAvailableRoutesWithConnections(
                source, destination, travelDate, maxStops);
        return ResponseEntity.ok(routes);
    }///////
    // Inner class for multiple booking requests
    public static class BookingRequest {
        private Integer trainId;
        private Integer tickets;
        
        public BookingRequest() {}
        
        public BookingRequest(Integer trainId, Integer tickets) {
            this.trainId = trainId;
            this.tickets = tickets;
        }
        
        public Integer getTrainId() { return trainId; }
        public void setTrainId(Integer trainId) { this.trainId = trainId; }
        
        public Integer getTickets() { return tickets; }
        public void setTickets(Integer tickets) { this.tickets = tickets; }
    }
}
