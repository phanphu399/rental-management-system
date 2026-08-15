package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class BuildingHasRoomsException extends ApiException {

    public BuildingHasRoomsException() {
        super(HttpStatus.CONFLICT, "BUILDING_HAS_ROOMS",
                "Building cannot be deleted because it still contains rooms");
    }
}
