package com.sport.event_service.repository;

import com.sport.event_service.model.EventStatus;
import com.sport.event_service.model.SportEvent;
import com.sport.event_service.model.SportType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EventRepository extends JpaRepository<SportEvent, Long> {

    @Query("SELECT event FROM SportEvent event WHERE " +
            "(:status IS NULL OR event.eventStatus = :status) AND " +
            "(:sportType IS NULL OR event.sportType = :sportType)")
    List<SportEvent> findByOptionalStatusAndSportType(
            @Param("status") EventStatus status,
            @Param("sportType") SportType sportType);
}
