package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class RoomCodeAlreadyExistsException extends ApiException {

    public RoomCodeAlreadyExistsException() {
        super(HttpStatus.CONFLICT, "ROOM_CODE_ALREADY_EXISTS",
                "A room with this code already exists in the building");
    }
}
