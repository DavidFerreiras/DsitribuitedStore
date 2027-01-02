package sic.saga.demo.stock.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import sic.saga.demo.stock.config.StockProperties;
import sic.saga.demo.stock.entity.Reservation;
import sic.saga.demo.stock.service.ContactStore.ContactStoreService;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/**
 * Sends the pending releases until each store confirms. This is what guarantees
 * that the stock comes back even if the store was offline when the order failed.
 */
@Slf4j
@Component
public class ReleaseRelay {

    private final ReservationLog reservationLog;
    private final ContactStoreService stores;
    private final StockProperties properties;

    public ReleaseRelay(ReservationLog reservationLog, ContactStoreService stores, StockProperties properties) {
        this.reservationLog = reservationLog;
        this.stores = stores;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${app.stock.release-interval-ms:2000}", initialDelayString = "${app.stock.release-interval-ms:2000}")
    public void releasePending() {
        reservationLog.rejectAbandoned(Instant.now().minusMillis(2 * properties.getReserveDeadlineMs()));

        Set<String> offline = new HashSet<>();
        for (Reservation r : reservationLog.releasing()) {
            String store = r.getStore().getCode();
            if (offline.contains(store)) {
                continue;
            }
            try {
                if (stores.release(store, r.getTransactionId(), r.getProduct().getSku())) {
                    reservationLog.released(r);
                    log.info("Released {} of {} at {} (transaction {})", r.getQty(), r.getProduct().getSku(), store, r.getTransactionId());
                } else {
                    offline.add(store);
                }
            } catch (AmqpException e) {
                log.warn("Releases postponed, broker unavailable: {}", e.getMessage());
                return;
            }
        }
    }
}
