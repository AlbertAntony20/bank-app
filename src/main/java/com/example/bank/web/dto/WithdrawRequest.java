
package com.example.bank.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record WithdrawRequest(

        @NotBlank
        String accountNumber,

        @Positive
        double amount) {
}
