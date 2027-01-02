package sic.saga.demo.order.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** An order in the history of a customer. Never has the card number. */
public class OrderSummary {

    private final String transactionId;
    private final String status;
    private final String detail;
    private final Instant createdAt;
    private final String deliveryAddress;
    private final BigDecimal total;
    private final List<ItemList> items;

    public OrderSummary(String transactionId, String status, String detail, Instant createdAt, OrderMessage order) {
        this.transactionId = transactionId;
        this.status = status;
        this.detail = detail;
        this.createdAt = createdAt;
        this.deliveryAddress = order.getDeliveryAddress();
        this.total = order.total();
        this.items = order.getItemLists();
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getStatus() {
        return status;
    }

    public String getDetail() {
        return detail;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getDeliveryAddress() {
        return deliveryAddress;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public List<ItemList> getItems() {
        return items;
    }
}
