package com.sport.event_service.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.Date;

@Data
@AllArgsConstructor
public class SportEventDto {

    @NotBlank(message = "Name cannot be blank")
    private String name;

    @NotNull(message = "Sport type is required")
    private String sportType;

    @NotNull(message = "Event status is required")
    private String eventStatus;

    @NotNull(message = "Start time is required")
    private Date startTime;
}
