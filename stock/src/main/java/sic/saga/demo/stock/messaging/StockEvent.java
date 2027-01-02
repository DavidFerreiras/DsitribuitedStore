package sic.saga.demo.stock.messaging;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Published by a location when its stock changes (with the movement that caused
 * the change) and periodically as a full snapshot (without a movement).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StockEvent {
    private String storeCode;
    private String storeName;
    private String locationType;
    private List<StockLevel> stock;
    private Movement movement;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Movement {
        private UUID eventId;
        private UUID transactionId;
        private String sku;
        private BigDecimal qtyDelta;
        private String reason;
        private Instant createdAt;
    }
}
