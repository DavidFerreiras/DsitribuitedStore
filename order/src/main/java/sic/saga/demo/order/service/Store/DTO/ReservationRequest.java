package sic.saga.demo.order.service.Store.DTO;

import java.math.BigDecimal;
import java.util.List;

/** ReserveStock request of the stock service. */
public class ReservationRequest {

    private final String transactionId;
    private final List<Item> items;

    public ReservationRequest(String transactionId, List<Item> items) {
        this.transactionId = transactionId;
        this.items = items;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public List<Item> getItems() {
        return items;
    }

    public static class Item {
        private final String sku;
        private final BigDecimal quantity;

        public Item(String sku, BigDecimal quantity) {
            this.sku = sku;
            this.quantity = quantity;
        }

        public String getSku() {
            return sku;
        }

        public BigDecimal getQuantity() {
            return quantity;
        }
    }
}
