package com.rental.common.error;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Test-only controller used to exercise {@link GlobalExceptionHandler} via
 * MockMvc. Lives in the test sources so it never ships in the production jar.
 */
@RestController
public class TestErrorController {

    @PostMapping("/test/validation")
    public void validation(@Valid @RequestBody TestRequest request) {
    }

    @GetMapping("/test/error")
    public void error() {
        throw new IllegalStateException("internal-secret-detail");
    }

    public record TestRequest(@NotBlank String name) {
    }
}
