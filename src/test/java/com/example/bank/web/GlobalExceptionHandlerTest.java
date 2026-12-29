
package com.example.bank.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.example.bank.AccountNotFoundException;
import com.example.bank.InsufficientFundsException;
import com.example.bank.web.dto.ErrorResponse;

import jakarta.persistence.OptimisticLockException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MissingServletRequestParameterException;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
    }

    @Test
    void shouldHandleAccountNotFound() {
        ResponseEntity<ErrorResponse> response =
                handler.handleAccountNotFound(
                        new AccountNotFoundException("ACC9999"));

        assertResponse(response, HttpStatus.NOT_FOUND,
                "ACCOUNT_NOT_FOUND", "accountNumber");
    }

    @Test
    void shouldHandleInsufficientFunds() {
        ResponseEntity<ErrorResponse> response =
                handler.handleInsufficientFunds(
                        new InsufficientFundsException("Insufficient funds"));

        assertResponse(response, HttpStatus.valueOf(422),
                "INSUFFICIENT_FUNDS", "amount");
    }

    @Test
    void shouldHandleIllegalArgument() {
        ResponseEntity<ErrorResponse> response =
                handler.handleIllegalArgument(
                        new IllegalArgumentException("Invalid account type"));

        assertResponse(response, HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR", null);
    }

    @Test
    void shouldHandleIllegalState() {
        ResponseEntity<ErrorResponse> response =
                handler.handleIllegalState(
                        new IllegalStateException("Invalid state"));

        assertResponse(response, HttpStatus.BAD_REQUEST,
                "INVALID_STATE", null);
    }

    @Test
    void shouldHandleMissingRequestParameter() {
        ResponseEntity<ErrorResponse> response =
                handler.handleMissingParameter(
                        new MissingServletRequestParameterException(
                                "accountNumber", "String"));

        assertResponse(response, HttpStatus.BAD_REQUEST,
                "MISSING_PARAM", "accountNumber");
    }

    @Test
    void shouldHandleDuplicateEntry() {
        ResponseEntity<ErrorResponse> response =
                handler.handleDataIntegrityViolation(
                        integrityException("Duplicate entry 'ACC1'"));

        assertResponse(response, HttpStatus.CONFLICT,
                "DUPLICATE_ENTRY", null);
    }

    @Test
    void shouldHandleForeignKeyViolation() {
        ResponseEntity<ErrorResponse> response =
                handler.handleDataIntegrityViolation(
                        integrityException("foreign key constraint fails"));

        assertResponse(response, HttpStatus.CONFLICT,
                "FK_VIOLATION", null);
    }

    @Test
    void shouldHandleFieldTooLong() {
        ResponseEntity<ErrorResponse> response =
                handler.handleDataIntegrityViolation(
                        integrityException("Data too long for column"));

        assertResponse(response, HttpStatus.CONFLICT,
                "FIELD_TOO_LONG", null);
    }

    @Test
    void shouldHandleGenericConstraintViolation() {
        ResponseEntity<ErrorResponse> response =
                handler.handleDataIntegrityViolation(
                        integrityException("Other constraint failure"));

        assertResponse(response, HttpStatus.CONFLICT,
                "CONSTRAINT_VIOLATION", null);
    }

    @Test
    void shouldHandleJpaOptimisticLock() {
        ResponseEntity<ErrorResponse> response =
                handler.handleConcurrentModification(
                        new OptimisticLockException("Conflict"));

        assertResponse(response, HttpStatus.CONFLICT,
                "CONCURRENT_MODIFICATION", null);
    }

    @Test
    void shouldHandleSpringOptimisticLock() {
        ResponseEntity<ErrorResponse> response =
                handler.handleConcurrentModification(
                        new ObjectOptimisticLockingFailureException(
                                "AccountEntity", "ACC1"));

        assertResponse(response, HttpStatus.CONFLICT,
                "CONCURRENT_MODIFICATION", null);
    }

    private DataIntegrityViolationException integrityException(
            String message) {

        return new DataIntegrityViolationException(
                "Database constraint failure",
                new RuntimeException(message));
    }

    private void assertResponse(
            ResponseEntity<ErrorResponse> response,
            HttpStatus expectedStatus,
            String expectedCode,
            String expectedField) {

        assertEquals(expectedStatus, response.getStatusCode());
        assertEquals(expectedCode, response.getBody().code());
        assertEquals(expectedField, response.getBody().field());
    }
}
