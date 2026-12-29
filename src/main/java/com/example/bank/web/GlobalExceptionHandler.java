
package com.example.bank.web;

import com.example.bank.AccountNotFoundException;
import com.example.bank.InsufficientFundsException;
import com.example.bank.web.dto.ErrorResponse;

import jakarta.persistence.OptimisticLockException;
import jakarta.validation.ConstraintViolationException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(AccountNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleAccountNotFound(
            AccountNotFoundException exception) {

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse(
                        "ACCOUNT_NOT_FOUND",
                        exception.getMessage(),
                        "accountNumber"));
    }

    @ExceptionHandler(InsufficientFundsException.class)
    public ResponseEntity<ErrorResponse> handleInsufficientFunds(
            InsufficientFundsException exception) {

        return ResponseEntity.status(422)
                .body(new ErrorResponse(
                        "INSUFFICIENT_FUNDS",
                        exception.getMessage(),
                        "amount"));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(
            MethodArgumentNotValidException exception) {

        var fieldError = exception.getBindingResult().getFieldError();

        return ResponseEntity.badRequest()
                .body(new ErrorResponse(
                        "VALIDATION_ERROR",
                        fieldError != null
                                ? fieldError.getDefaultMessage()
                                : "Invalid request",
                        fieldError != null
                                ? fieldError.getField()
                                : null));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(
            ConstraintViolationException exception) {

        var violation = exception.getConstraintViolations()
                .stream()
                .findFirst();

        return ResponseEntity.badRequest()
                .body(new ErrorResponse(
                        "VALIDATION_ERROR",
                        violation.map(v -> v.getMessage())
                                .orElse("Constraint violation"),
                        violation.map(v -> v.getPropertyPath().toString())
                                .orElse(null)));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParameter(
            MissingServletRequestParameterException exception) {

        return ResponseEntity.badRequest()
                .body(new ErrorResponse(
                        "MISSING_PARAM",
                        "Required parameter: " + exception.getParameterName(),
                        exception.getParameterName()));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleInvalidParameter(
            MethodArgumentTypeMismatchException exception) {

        return ResponseEntity.badRequest()
                .body(new ErrorResponse(
                        "INVALID_PARAM",
                        "Invalid value for parameter: " + exception.getName(),
                        exception.getName()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(
            DataIntegrityViolationException exception) {

        String root = exception.getMostSpecificCause().getMessage();
        String code = "CONSTRAINT_VIOLATION";

        if (root != null) {
            if (root.contains("Duplicate entry")) {
                code = "DUPLICATE_ENTRY";
            } else if (root.contains("foreign key")) {
                code = "FK_VIOLATION";
            } else if (root.contains("Data too long")) {
                code = "FIELD_TOO_LONG";
            }
        }

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(
                        code,
                        "The database rejected the request due to a data constraint.",
                        null));
    }

    @ExceptionHandler({
            ObjectOptimisticLockingFailureException.class,
            OptimisticLockException.class
    })
    public ResponseEntity<ErrorResponse> handleConcurrentModification(
            Exception exception) {

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(
                        "CONCURRENT_MODIFICATION",
                        "The account was modified by another operation. Please retry.",
                        null));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(
            IllegalArgumentException exception) {

        return ResponseEntity.badRequest()
                .body(new ErrorResponse(
                        "VALIDATION_ERROR",
                        exception.getMessage(),
                        null));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleIllegalState(
            IllegalStateException exception) {

        return ResponseEntity.badRequest()
                .body(new ErrorResponse(
                        "INVALID_STATE",
                        exception.getMessage(),
                        null));
    }
}
