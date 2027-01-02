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
public class ReserveStockResult {
    private UUID transactionId;
    private boolean reserved;
    private String status;
    /** Where each product was reserved. Empty when nothing is reserved. */
    private List<Allocation> allocations;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Allocation {
        private String sku;
        private String storeCode;
        private BigDecimal quantity;
    }
}
