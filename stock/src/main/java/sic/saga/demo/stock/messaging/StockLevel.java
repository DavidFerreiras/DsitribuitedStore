package sic.saga.demo.stock.messaging;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** Stock of one product, as stated by the location that owns it. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StockLevel {
    private String sku;
    private String productName;
    private BigDecimal qtyOnHand;
    private BigDecimal safetyStock;
    private long version;
    /** Current price without VAT. Only in the snapshots. */
    private BigDecimal price;
}
