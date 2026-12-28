package sic.saga.demo.order.service.Store.DTO;

import java.math.BigDecimal;

import java.math.BigDecimal;
import java.util.Objects;

public class InventoryMovement {

    private final String sku;
    private final String storeCode;
    private final BigDecimal quantity;

    public InventoryMovement(String sku, String storeCode, BigDecimal quantity) {
        this.sku = sku;
        this.storeCode = storeCode;
        this.quantity = quantity;
    }

    public String getSku() {
        return sku;
    }

    public String getStoreCode() {
        return storeCode;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    @Override
    public int hashCode() {
        return Objects.hash(sku, storeCode, quantity);
    }

    @Override
    public String toString() {
        return "InventoryMovement{" +
                "sku='" + sku + '\'' +
                ", storeCode='" + storeCode + '\'' +
                ", quantity=" + quantity +
                '}';
    }
}