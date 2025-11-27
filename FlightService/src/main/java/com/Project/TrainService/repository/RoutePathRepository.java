package com.Project.TrainService.repository;

import com.Project.TrainService.entity.RoutePath;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface RoutePathRepository extends JpaRepository<RoutePath, Long> {

    Optional<RoutePath> findBySourceAndDestinationAndTravelDateAndTrainIds(
            String source,
            String destination,
            LocalDate travelDate,
            List<Integer> trainIds
    );

    List<RoutePath> findBySourceAndDestinationAndTravelDate(String source, String destination, LocalDate travelDate);
}
