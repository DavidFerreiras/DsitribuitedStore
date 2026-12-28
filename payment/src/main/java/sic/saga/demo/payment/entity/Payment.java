/*
MIT License

Copyright (c) 2025-2026, Nuno Datia, ISEL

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
package sic.saga.demo.payment.entity;

import javax.persistence.*;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.math.BigDecimal;

@Entity
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne
    @JoinColumn(name = "creditcard_id", referencedColumnName = "id")
    private  CreditCard creditCard;

    @Column(name = "amount")
    private BigDecimal amount;

    @Column(name = "issuer")
    private String issuer;

    @Column(name = "transaction")
    private String transaction;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;
    public Long getId() {
        return id;
    }

    public CreditCard getCreditCardId() {
        return creditCard;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getIssuer() {
        return issuer;
    }

    public String getTransaction() {
        return transaction;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt.toLocalDateTime();
    }
    public void setCreditCardId(CreditCard creditCardId) {
        this.creditCard = creditCardId;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    public void setTransaction(String transaction) {
        this.transaction = transaction;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
