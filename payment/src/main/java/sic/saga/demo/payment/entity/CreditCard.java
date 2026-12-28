package sic.saga.demo.payment.entity;

import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;

import javax.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "creditcard")
public class CreditCard {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @ManyToOne
    @JoinColumn(name = "customer_id", referencedColumnName = "id")
    private Customer customer;

    @ManyToOne
    @JoinColumn(name = "creditcardtype_id", referencedColumnName = "creditcardtype_id")
    private CreditCardType creditCardType;

    @Column(name = "cardnumber")
    private String cardNumber;

    @Column(name = "plafond", precision = 6, scale = 2)
    private BigDecimal plafond;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        this.customer = customer;
    }

    public CreditCardType getCreditCardType() {
        return creditCardType;
    }

    public void setCreditCardType(CreditCardType creditCardType) {
        this.creditCardType = creditCardType;
    }

    public String getCardNumber() {
        return cardNumber;
    }

    public void setCardNumber(String cardNumber) {
        this.cardNumber = cardNumber;
    }

    public BigDecimal getPlafond() {
        return plafond;
    }

    public void setPlafond(BigDecimal plafond) {
        this.plafond = plafond;
    }

    @Override
    public String toString() {
        return "CreditCard{" +
                "id=" + id +
                ", customer=" + customer +
                ", creditCardType=" + creditCardType +
                ", cardNumber='" + cardNumber + '\'' +
                ", plafond=" + plafond +
                '}';
    }
}
