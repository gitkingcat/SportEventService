package com.sport.event_service.service.exceptions;

public class EventNotFoundException extends RuntimeException {
     public EventNotFoundException(Long id) {
        super("Event with id " + id + " not found");
    }
}
