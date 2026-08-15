package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class BuildingNotFoundException extends ApiException {

    public BuildingNotFoundException() {
        super(HttpStatus.NOT_FOUND, "BUILDING_NOT_FOUND", "Building not found");
    }
}
