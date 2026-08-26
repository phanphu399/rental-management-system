package com.rental.tenant.api;

import java.time.LocalDate;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateTenantRequest(
        @NotBlank @Size(max = 255) String fullName,
        @Past LocalDate dob,
        @Pattern(regexp = "^[0-9+\\- ]{6,20}$") String phone,
        @Email String email,
        @Size(max = 20) String idNumber,
        LocalDate idIssuedDate,
        @Size(max = 255) String idIssuedPlace,
        @Valid CreateLinkedUser createUser) {

    /** Optional login-account creation for a tenant (decision D8/ADR-0005). */
    public record CreateLinkedUser(
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 72) String password) {
    }
}
