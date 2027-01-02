package sic.saga.demo.order.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import sic.saga.demo.order.model.ItemList;
import sic.saga.demo.order.model.OrderMessage;
import sic.saga.demo.order.model.OrderResult;
import sic.saga.demo.order.model.OrderSummary;
import sic.saga.demo.order.model.SagaLog;
import sic.saga.demo.order.repository.SagaLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import sic.saga.demo.order.service.Payment.PaymentService;
import sic.saga.demo.order.service.Store.DTO.CatalogProduct;
import sic.saga.demo.order.service.Store.DTO.ReservationResponse;
import sic.saga.demo.order.service.Store.StockService;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Orchestrates the saga of an online order. The saga id is the transaction id
 * given to the stock and payment services.
 *
 * START -> STOCK -> PAYMENT -> END
 *   |        |
 *   |        +-> PAYMENT_FAIL (refund if it was paid, release the stock) -> ERROR
 *   +-> STOCK_FAIL (release the stock) -> ERROR
 *
 * A saga stays in STOCK_FAIL or PAYMENT_FAIL until its compensation succeeds.
 * {@link SagaRecoveryJob} retries it.
 * */
@Service
public class OrderService {

    private Logger __logger = LoggerFactory.getLogger(getClass());

    public enum State {
        START(0),
        STOCK(1),
        STOCK_FAIL(2),
        PAYMENT(3),
        PAYMENT_FAIL(4),
        END(5),
        ERROR(6);

        private final int value;
        State(int val) { this.value = val; }
        public int getValue() { return value; }

        public static State fromValue(int val) {
            for (State s : values())
                if (s.value == val) return s;
            throw new IllegalArgumentException("Unknown state: " + val);
        }
    }

    @Autowired private SagaLogRepository _repo;
    @Autowired private StockService _stockService;
    @Autowired private PaymentService _paymentService;
    @Autowired private ObjectMapper _mapper;

    public OrderResult doSaga(OrderMessage order, UUID customerId) {
        prepare(order);
        SagaLog s = init(order, customerId);
        Progress progress = new Progress();
        orchestrate(s, order, progress);
        return result(s, progress.reservation);
    }

    /** Returns null when the order doesn't exist or belongs to another customer. */
    public OrderResult getSaga(String sagaId, UUID customerId) {
        return _repo.findByIdAndCustomerId(sagaId, customerId).map(s -> result(s, null)).orElse(null);
    }

    /** The orders of a customer, newest first. */
    public List<OrderSummary> orders(UUID customerId) {
        return _repo.findByCustomerIdOrderByCreatedAtDesc(customerId).stream().map(s -> {
            try {
                return new OrderSummary(s.getId(), status(State.fromValue(s.getState())), s.getDetail(),
                        s.getCreatedAt().toInstant(), _mapper.readValue(s.getOrderInfo(), OrderMessage.class));
            } catch (IOException e) {
                throw new IllegalStateException("Order " + s.getId() + " can't be read", e);
            }
        }).collect(Collectors.toList());
    }

    /**
     * Validates the order and fills the prices from the catalogue. They are stored
     * with the order, so a refund has the same amount even if the price changes.
     */
    private void prepare(OrderMessage order) {
        if (order.getItemLists() == null || order.getItemLists().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The order has no items");
        }
        if (order.getCardid() == null || order.getCardid().trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The card is required");
        }
        order.setIssuer("SIC Sales");
        for (ItemList item : order.getItemLists()) {
            if (item.getSku() == null || item.getQuantity() <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each item needs a sku and a positive quantity");
            }
            CatalogProduct product;
            try {
                product = _stockService.product(item.getSku());
            } catch (RestClientException e) {
                __logger.error("The prices can't be read: {}", e.getMessage());
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The catalogue is unavailable. Nothing was charged");
            }
            if (product == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown product " + item.getSku());
            }
            item.setName(product.getName());
            item.setUnitPrice(product.getPrice().floatValue());
        }
    }

    /**
     * Resumes a saga that stopped halfway. When the last step has no known result
     * the order is undone, because the customer never got a confirmation.
     */
    public void recover(SagaLog s) throws IOException {
        State state = State.fromValue(s.getState());
        __logger.warn("Recovering saga {} from state {}", s.getId(), state);
        if (state == State.START) {
            fail(s, State.STOCK_FAIL, "Interrupted while reserving stock");
        } else if (state == State.STOCK) {
            fail(s, State.PAYMENT_FAIL, "Interrupted while paying");
        }
        orchestrate(s, _mapper.readValue(s.getOrderInfo(), OrderMessage.class), new Progress());
    }

    public SagaLog init(OrderMessage order, UUID customerId) {
        String sagaId = UUID.randomUUID().toString();
        __logger.info("Starting saga {}", sagaId);
        try {
            return _repo.saveAndFlush(new SagaLog(sagaId, customerId, State.START.getValue(), _mapper.writeValueAsString(order)));
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Invalid order", e);
        }
    }

    private void orchestrate(SagaLog s, OrderMessage order, Progress progress) {
        State current = State.fromValue(s.getState());

        while (current != State.END && current != State.ERROR) {
            State previous = current;
            switch (current) {
                case START:
                    current = reserveStock(s, order, progress);
                    break;
                case STOCK:
                    current = processPayment(s, order);
                    break;
                case PAYMENT:
                    current = completeOrder(s);
                    break;
                default:
                    current = compensate(s, order, current);
                    break;
            }
            if (current == previous) {
                return; // the compensation failed, SagaRecoveryJob tries again
            }
        }
    }

    private State reserveStock(SagaLog s, OrderMessage order, Progress progress) {
        try {
            progress.reservation = _stockService.reserveStock(s.getId(), order);
            if (progress.reservation.isReserved()) {
                __logger.info("Stock reserved for saga {}", s.getId());
                return transition(s, State.STOCK);
            }
            return fail(s, State.STOCK_FAIL, "Not enough stock");
        } catch (Exception e) {
            __logger.error("Stock reservation failed for saga {}: {}", s.getId(), e.getMessage());
            return fail(s, State.STOCK_FAIL, "Stock service: " + e.getMessage());
        }
    }

    private State processPayment(SagaLog s, OrderMessage order) {
        try {
            _paymentService.pay(order, s.getId());
            __logger.info("Payment processed for saga {}", s.getId());
            return transition(s, State.PAYMENT);
        } catch (Exception e) {
            __logger.error("Payment failed for saga {}: {}", s.getId(), e.getMessage());
            return fail(s, State.PAYMENT_FAIL, "Payment service: " + e.getMessage());
        }
    }

    private State completeOrder(SagaLog s) {
        __logger.info("Saga {} completed successfully", s.getId());
        return transition(s, State.END);
    }

    /**
     * Undoes the steps in reverse order. A step that failed is undone too: after a
     * timeout it may have been executed. Both operations can be repeated.
     */
    private State compensate(SagaLog s, OrderMessage order, State failedAt) {
        __logger.warn("Compensating saga {} from state {}", s.getId(), failedAt);
        try {
            if (failedAt == State.PAYMENT_FAIL) {
                _paymentService.refund(order, s.getId());
            }
            _stockService.releaseStock(s.getId());
            return transition(s, State.ERROR);
        } catch (Exception e) {
            __logger.error("Compensation of saga {} failed, will try again: {}", s.getId(), e.getMessage());
            return transition(s, failedAt);
        }
    }

    private State fail(SagaLog s, State next, String detail) {
        s.setDetail(detail);
        return transition(s, next);
    }

    private State transition(SagaLog s, State next) {
        s.setState(next.getValue());
        _repo.saveAndFlush(s);
        return next;
    }

    private static OrderResult result(SagaLog s, ReservationResponse reservation) {
        State state = State.fromValue(s.getState());
        return new OrderResult(status(state), s.getId(), state.name(), s.getDetail(),
                state == State.END && reservation != null ? reservation.getAllocations() : null);
    }

    private static String status(State state) {
        return state == State.END ? "Success" : state == State.ERROR ? "Failed" : "Pending";
    }

    private static class Progress {
        private ReservationResponse reservation;
    }
}
