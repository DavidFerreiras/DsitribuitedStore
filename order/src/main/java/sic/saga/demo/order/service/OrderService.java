package sic.saga.demo.order.service;

import sic.saga.demo.order.model.OrderMessage;
import sic.saga.demo.order.model.SagaLog;
import sic.saga.demo.order.repository.SagaLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
//import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import sic.saga.demo.order.service.Payment.PaymentService;
import sic.saga.demo.order.service.Store.StockService;

import java.util.UUID;

/**
 * This a simplified version of what an order service can be.
 * It must implement the SAGA pattern, in its orchestrated variation.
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

    public void doSaga(OrderMessage order) {
        SagaLog s = init(order);
        orchestrate(s, order);
    }

    public SagaLog getSaga(String sagaId) {
        return _repo.findById(sagaId).orElse(null);
    }

    @Transactional
    public SagaLog init(OrderMessage order) {
        String sagaId = UUID.randomUUID().toString();
        __logger.info("Starting saga for order: {}", order);
        SagaLog s = new SagaLog(sagaId, State.START.getValue(), order.toString());
        _repo.saveAndFlush(s);
        return s;
    }

    private void orchestrate(SagaLog s, OrderMessage order) {
        State current = State.fromValue(s.getState());

        while (current != State.END && current != State.ERROR) {
            switch (current) {
                case START:
                    current = reserveStock(s, order);
                    break;
                case STOCK:
                    current = processPayment(s, order);
                    break;
                case PAYMENT:
                    current = completeOrder(s);
                    break;
                case STOCK_FAIL:
                    current = compensate(s, order, current);
                    break;
                case PAYMENT_FAIL:
                    current = compensate(s, order, current);
                    break;
                default:
                    current = transition(s, State.ERROR);
                    break;
            }
        }
    }

    @Transactional
    public State reserveStock(SagaLog s, OrderMessage order) {
        try {
            _stockService.reserveStock(order);
            __logger.info("Stock reserved for saga {}", s.getId());
            return transition(s, State.STOCK);
        } catch (Exception e) {
            __logger.error("Stock reservation failed for saga {}: {}", s.getId(), e.getMessage());
            return transition(s, State.STOCK_FAIL);
        }
    }

    @Transactional
    public State processPayment(SagaLog s, OrderMessage order) {
        try {
            _paymentService.pay(order, s.getId());
            __logger.info("Payment processed for saga {}", s.getId());
            return transition(s, State.PAYMENT);
        } catch (Exception e) {
            __logger.error("Payment failed for saga {}: {}", s.getId(), e.getMessage());
            return transition(s, State.PAYMENT_FAIL);
        }
    }

    @Transactional
    public State completeOrder(SagaLog s) {
        __logger.info("Saga {} completed successfully", s.getId());
        return transition(s, State.END);
    }

    //
    @Transactional
    public State compensate(SagaLog s, OrderMessage order, State failedAt) {
        __logger.warn("Compensating saga {} from state {}", s.getId(), failedAt);
        if(failedAt == State.STOCK_FAIL){
            __logger.info("An error occurred while reserving stock for saga {}", s.getId());
        }
        if (failedAt == State.PAYMENT_FAIL) {
            try {
                _stockService.releaseStock(order);
                __logger.info("Stock released for saga {}", s.getId());
            } catch (Exception e) {
                __logger.error("Compensation failed for saga {}: {}", s.getId(), e.getMessage());
            }
        }

        return transition(s, State.ERROR);
    }

    @Transactional
    public State transition(SagaLog s, State next) {
        s.setState(next.getValue());
        _repo.saveAndFlush(s);
        return next;
    }
    // 84 payment
    // 85 store
    // 86 order

}