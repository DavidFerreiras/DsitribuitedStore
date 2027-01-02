package sic.saga.demo.stock.model;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** Stock of one product at one location. */
@Data
@AllArgsConstructor
public class StockView {
    private String sku;
    private String productName;
    private String storeCode;
    private String storeName;
    private String locationType;
    private BigDecimal qtyOnHand;
    private BigDecimal safetyStock;
    /** What an online order may reserve: qtyOnHand - safetyStock, never negative. */
    private BigDecimal available;
    /** true: the store answered just now. false: last synchronised value. */
    private boolean live;
    private Instant lastSyncAt;
}
