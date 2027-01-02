package sic.saga.demo.stock.model;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

/** A product as sold online. */
@Data
@AllArgsConstructor
public class CatalogProduct {
    private String sku;
    private String name;
    private String description;
    /** Price of headquarters, with VAT: what the customer pays per unit. */
    private BigDecimal price;
    /** The most that one order can have, because each product comes from a single location. */
    private BigDecimal available;
}
