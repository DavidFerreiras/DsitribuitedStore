package sic.saga.demo.order.service.Store.DTO;

import java.math.BigDecimal;

/** Product of the online catalogue of the stock service. The price includes VAT. */
public class CatalogProduct {

    private String name;
    private BigDecimal price;

    public CatalogProduct() {
    }

    public CatalogProduct(String name, BigDecimal price) {
        this.name = name;
        this.price = price;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }
}
