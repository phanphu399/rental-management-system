package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class BuildingNameExistsException extends ApiException {

    public BuildingNameExistsException() {
        super(HttpStatus.CONFLICT, "BUILDING_NAME_EXISTS",
                "A building with this name already exists for this landlord");
    }
}
