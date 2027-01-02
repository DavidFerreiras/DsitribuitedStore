package sic.saga.demo.order.service.Store.DTO;

import java.math.BigDecimal;
import java.util.List;

/** ReserveStock answer of the stock service. */
public class ReservationResponse {

    private boolean reserved;
    private List<Allocation> allocations;

    public boolean isReserved() {
        return reserved;
    }

    public void setReserved(boolean reserved) {
        this.reserved = reserved;
    }

    public List<Allocation> getAllocations() {
        return allocations;
    }

    public void setAllocations(List<Allocation> allocations) {
        this.allocations = allocations;
    }

    /** Where a product was reserved. */
    public static class Allocation {
        private String sku;
        private String storeCode;
        private BigDecimal quantity;

        public String getSku() {
            return sku;
        }

        public void setSku(String sku) {
            this.sku = sku;
        }

        public String getStoreCode() {
            return storeCode;
        }

        public void setStoreCode(String storeCode) {
            this.storeCode = storeCode;
        }

        public BigDecimal getQuantity() {
            return quantity;
        }

        public void setQuantity(BigDecimal quantity) {
            this.quantity = quantity;
        }
    }
}
