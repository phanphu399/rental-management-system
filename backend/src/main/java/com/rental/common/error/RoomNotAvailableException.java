package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class RoomNotAvailableException extends ApiException {

    public RoomNotAvailableException() {
        super(HttpStatus.CONFLICT, "ROOM_NOT_AVAILABLE", "Room is not available for a new contract");
    }
}
