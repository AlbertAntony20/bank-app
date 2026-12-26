
package com.example.bank.web.dto;

public record ErrorResponse(
        String code,
        String message,
        String field) {
}
