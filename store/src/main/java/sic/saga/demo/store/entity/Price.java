/*
MIT License

Copyright (c) 2025, Nuno Datia, ISEL

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
*/
package sic.saga.demo.store.entity;

import javax.persistence.*;
import java.math.BigDecimal;


@Entity
@Table(name = "prices", schema = "retail")
public class Price {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "price_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false,
            foreignKey = @ForeignKey(name = "prices_product_id_fkey"))
    private Product product;

    // Nullable: global price if no store is set
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "store_id",
            foreignKey = @ForeignKey(name = "prices_store_id_fkey"))
    private Store store;

    @Column(name = "price", nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "effective", nullable = false, columnDefinition = "daterange")
    private String effective;

    /* Convenience helpers */
    public void setEffective(java.time.LocalDate from, java.time.LocalDate to) {
        if (!from.isBefore(to)) throw new IllegalArgumentException("from < to required");
        this.effective = "[" + from + "," + to + ")"; // inclusive lower, exclusive upper
    }
    public boolean effectiveContains(java.time.LocalDate day) {
        return (day.isAfter(java.time.LocalDate.parse(effective.substring(1, 11))) ||
                day.isEqual(java.time.LocalDate.parse(effective.substring(1, 11))))
                &&
                day.isBefore(java.time.LocalDate.parse(effective.substring(13, 23)));
    }

    private boolean isValidRange(String range)
    {
        java.time.LocalDate.parse(range.substring(1, 11));
        java.time.LocalDate.parse(range.substring(13, 23));
        return true; //if no DateTimeParseException then is ok
    }

    public Price(Product product, Store store, BigDecimal amount, String effective) {
        this.product = product;
        this.store = store;
        this.amount = amount;
        this.effective = effective;
    }
    public Price(){}

    public Long getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public Store getStore() {
        return store;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getEffective() {
        return effective;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    public void setStore(Store store) {
        this.store = store;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public void setEffective(String effective) {
        if(isValidRange(effective))
            this.effective = effective;
    }
}
