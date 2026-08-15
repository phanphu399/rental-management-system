package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class RoomNotFoundException extends ApiException {

    public RoomNotFoundException() {
        super(HttpStatus.NOT_FOUND, "ROOM_NOT_FOUND", "Room not found");
    }
}
