package sic.saga.demo.order.service.Store.DTO;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public class InventoryDTO {

    private final String storeCode;
    private final String storeName;
    private final String productSku;
    private final String productName;
    private final BigDecimal qtyOnHand;
    private final BigDecimal safetyStock;
    private final Instant updatedAt;

    public InventoryDTO(String storeCode, String storeName,
                        String productSku, String productName,
                        BigDecimal qtyOnHand, BigDecimal safetyStock,
                        Instant updatedAt) {
        this.storeCode = storeCode;
        this.storeName = storeName;
        this.productSku = productSku;
        this.productName = productName;
        this.qtyOnHand = qtyOnHand;
        this.safetyStock = safetyStock;
        this.updatedAt = updatedAt;
    }

    public String getStoreCode() {
        return storeCode;
    }

    public String getStoreName() {
        return storeName;
    }

    public String getProductSku() {
        return productSku;
    }

    public String getProductName() {
        return productName;
    }

    public BigDecimal getQtyOnHand() {
        return qtyOnHand;
    }

    public BigDecimal getSafetyStock() {
        return safetyStock;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    @Override
    public String toString() {
        return "InventoryDTO{" +
                "storeCode='" + storeCode + '\'' +
                ", storeName='" + storeName + '\'' +
                ", productSku='" + productSku + '\'' +
                ", productName='" + productName + '\'' +
                ", qtyOnHand=" + qtyOnHand +
                ", safetyStock=" + safetyStock +
                ", updatedAt=" + updatedAt +
                '}';
    }
}