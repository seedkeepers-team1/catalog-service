package com.seedkeepers.catalogservice.lot;

public class LotNotFoundException extends RuntimeException {

    public LotNotFoundException(long id) {
        super("No seed lot with id " + id);
    }
}