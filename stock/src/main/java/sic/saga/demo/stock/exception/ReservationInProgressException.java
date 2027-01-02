package sic.saga.demo.stock.exception;

import java.util.UUID;

public class ReservationInProgressException extends RuntimeException {
    public ReservationInProgressException(UUID transactionId) {
        super("Transaction " + transactionId + " is already being processed");
    }
}
