package com.seedkeepers.catalogservice.lot;

public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(long id) {
        super("Not enough packets available for seed lot " + id);
    }
}