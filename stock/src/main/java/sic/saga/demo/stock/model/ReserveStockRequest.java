package sic.saga.demo.stock.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReserveStockRequest {
    /** Given by the order service (its saga id). Repeating it returns the first answer. */
    private UUID transactionId;
    private List<Item> items;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {
        private String sku;
        private BigDecimal quantity;
    }
}
