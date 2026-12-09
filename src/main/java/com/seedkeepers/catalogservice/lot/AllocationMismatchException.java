package com.seedkeepers.catalogservice.lot;

import java.util.UUID;

public class AllocationMismatchException extends RuntimeException {

    public AllocationMismatchException(UUID orderId) {
        super("Order id " + orderId + " was already used with a different lot, amount or member");
    }
}