package com.seedkeepers.catalogservice.lot;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class LotErrors {

    @ExceptionHandler(LotNotFoundException.class)
    ProblemDetail notFound(LotNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, e, "LOT_NOT_FOUND");
    }

    @ExceptionHandler(InsufficientStockException.class)
    ProblemDetail notEnough(InsufficientStockException e) {
        return problem(HttpStatus.CONFLICT, e, "INSUFFICIENT_STOCK");
    }

    @ExceptionHandler(AllocationMismatchException.class)
    ProblemDetail mismatch(AllocationMismatchException e) {
        return problem(HttpStatus.CONFLICT, e, "ALLOCATION_CONFLICT");
    }

    private static ProblemDetail problem(HttpStatus status, RuntimeException e, String code) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, e.getMessage());
        problem.setProperty("code", code);
        return problem;
    }
}