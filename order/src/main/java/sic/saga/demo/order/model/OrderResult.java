package sic.saga.demo.order.model;

import sic.saga.demo.common.model.Result;
import sic.saga.demo.order.service.Store.DTO.ReservationResponse;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Outcome of an order. {@code status} is Success, Failed or Pending (the saga isn't finished). */
public class OrderResult extends Result {

    private final String transactionId;
    private final String sagaState;
    private final String detail;
    private final List<ReservationResponse.Allocation> allocations;

    public OrderResult(String status, String transactionId, String sagaState, String detail,
                       List<ReservationResponse.Allocation> allocations) {
        super(status, LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        this.transactionId = transactionId;
        this.sagaState = sagaState;
        this.detail = detail;
        this.allocations = allocations;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getSagaState() {
        return sagaState;
    }

    public String getDetail() {
        return detail;
    }

    public List<ReservationResponse.Allocation> getAllocations() {
        return allocations;
    }
}
