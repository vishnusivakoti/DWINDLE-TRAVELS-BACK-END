package com.Project.TrainService.entity;


import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.List;

@Entity
@Table(name = "route_paths")
public class RoutePath {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String routeId; // UUID

    @Column(nullable = false)
    private String source;

    @Column(nullable = false)
    private String destination;

    @Column(nullable = false)
    private LocalDate travelDate;

    @ElementCollection
    @CollectionTable(name = "route_train_ids", joinColumns = @JoinColumn(name = "route_path_id"))
    @Column(name = "train_id")
    private List<Integer> trainIds;

    private Integer totalPrice;
    private Double totalTravelTime;
    private Integer totalStops;
    private String routeType;
    private String routeDescription;
    private Boolean bookable;

    public RoutePath() {}

    // Getters and setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRouteId() { return routeId; }
    public void setRouteId(String routeId) { this.routeId = routeId; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }

    public LocalDate getTravelDate() { return travelDate; }
    public void setTravelDate(LocalDate travelDate) { this.travelDate = travelDate; }

    public List<Integer> getTrainIds() { return trainIds; }
    public void setTrainIds(List<Integer> trainIds) { this.trainIds = trainIds; }

    public Integer getTotalPrice() { return totalPrice; }
    public void setTotalPrice(Integer totalPrice) { this.totalPrice = totalPrice; }

    public Double getTotalTravelTime() { return totalTravelTime; }
    public void setTotalTravelTime(Double totalTravelTime) { this.totalTravelTime = totalTravelTime; }

    public Integer getTotalStops() { return totalStops; }
    public void setTotalStops(Integer totalStops) { this.totalStops = totalStops; }

    public String getRouteType() { return routeType; }
    public void setRouteType(String routeType) { this.routeType = routeType; }

    public String getRouteDescription() { return routeDescription; }
    public void setRouteDescription(String routeDescription) { this.routeDescription = routeDescription; }

    public Boolean getBookable() { return bookable; }
    public void setBookable(Boolean bookable) { this.bookable = bookable; }
}

