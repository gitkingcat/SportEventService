package com.sport.event_service.service.exceptions;

import com.sport.event_service.model.EventStatus;

public class InvalidStatusTransitionException extends RuntimeException {
    public InvalidStatusTransitionException(EventStatus from, EventStatus to) {
        super("Status " + from + " cannot be changed to " + to);
    }
}
