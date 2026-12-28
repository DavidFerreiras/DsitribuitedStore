package sic.saga.demo.order.service.Payment.DTO; // adjust package as needed

import java.math.BigDecimal;
import java.util.Objects;

public class PaymentMessage {

    private final String cardid;
    private final BigDecimal amount;
    private final String issuer;
    private final String transaction;

    public PaymentMessage(String cardid, BigDecimal amount, String issuer, String transaction) {
        this.cardid = cardid;
        this.amount = amount;
        this.issuer = issuer;
        this.transaction = transaction;
    }

    public String getCardid() {
        return cardid;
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
}