
package com.example.bank.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record OpenAccountRequest(

        @NotNull
        @Valid
        CustomerRequest customer,

        @NotBlank
        String accountType,

        @Positive
        double initialDeposit,

        Double overdraftLimit) {

    public record CustomerRequest(
            @NotBlank String id,
            @NotBlank String name,
            @NotBlank String email) {
    }
}
