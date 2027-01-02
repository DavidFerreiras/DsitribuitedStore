package sic.saga.demo.order.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import sic.saga.demo.order.model.SagaLog;
import sic.saga.demo.order.repository.SagaLogRepository;

import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;

/**
 * Finishes the sagas that stopped halfway: the order service crashed, or a
 * compensation failed because another service was unavailable.
 */
@Component
public class SagaRecoveryJob {

    private final Logger __logger = LoggerFactory.getLogger(getClass());
    private final SagaLogRepository repository;
    private final OrderService orderService;
    private final long staleAfterMs;

    public SagaRecoveryJob(SagaLogRepository repository, OrderService orderService,
                           @Value("${app.saga.stale-after-ms}") long staleAfterMs) {
        this.repository = repository;
        this.orderService = orderService;
        this.staleAfterMs = staleAfterMs;
    }

    @Scheduled(fixedDelayString = "${app.saga.recovery-interval-ms}", initialDelayString = "${app.saga.recovery-interval-ms}")
    public void recover() {
        ZonedDateTime before = ZonedDateTime.now().minus(staleAfterMs, ChronoUnit.MILLIS);
        for (SagaLog saga : repository.findByStateNotInAndUpdatedAtBefore(
                Arrays.asList(OrderService.State.END.getValue(), OrderService.State.ERROR.getValue()), before)) {
            try {
                orderService.recover(saga);
            } catch (Exception e) {
                __logger.error("Saga {} couldn't be recovered, will try again", saga.getId(), e);
            }
        }
    }
}
