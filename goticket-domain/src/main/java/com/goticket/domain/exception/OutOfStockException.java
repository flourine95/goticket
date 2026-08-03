package com.goticket.domain.exception;

public class OutOfStockException extends BusinessException {

    public OutOfStockException(String message) {
        super("TICKET_SOLD_OUT", message);
    }
}
