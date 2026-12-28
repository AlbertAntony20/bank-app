
package com.example.bank.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record TransferRequest(

        @NotBlank
        String fromAccount,

        @NotBlank
        String toAccount,

        @Positive
        double amount) {
}
