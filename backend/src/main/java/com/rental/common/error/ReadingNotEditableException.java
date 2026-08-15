package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class ReadingNotEditableException extends ApiException {

    public ReadingNotEditableException() {
        super(HttpStatus.CONFLICT, "READING_NOT_EDITABLE",
                "Reading is finalized and can only be changed through a correction");
    }
}
