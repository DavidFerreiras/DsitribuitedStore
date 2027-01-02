package sic.saga.demo.store.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SaleRequest {
    public enum PaymentMethod { CASH, CARD, WALLET, TRANSFER, OTHER }

    /** Chosen by the till, so that a sale can be repeated safely after a failure. */
    private UUID saleId;
    private List<Item> items;
    /** Registered customer of this database, or null. */
    private Long customerId;
    /** How the customer paid at the counter. The payment service isn't used. */
    private PaymentMethod paymentMethod = PaymentMethod.CASH;

    public SaleRequest(UUID saleId, List<Item> items) {
        this.saleId = saleId;
        this.items = items;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {
        private String sku;
        private BigDecimal quantity;
    }
}
