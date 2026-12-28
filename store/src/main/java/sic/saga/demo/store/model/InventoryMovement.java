package sic.saga.demo.store.model;

import java.math.BigDecimal;

public class InventoryMovement {

    private String sku;
    private String storeCode;
    private BigDecimal quantity;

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
    public String toString() {
        return "InventoryMovement{" +
                "sku='" + sku + '\'' +
                ", storeCode='" + storeCode + '\'' +
                ", quantity=" + quantity +
                '}';
    }
}
