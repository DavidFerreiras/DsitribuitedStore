package sic.saga.demo.store.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

/** Stock of this store that was taken for an online order. */
@Entity
@Table(name = "reservations", schema = "retail")
@Getter
@NoArgsConstructor
public class Reservation {

    public enum Status { RESERVED, REJECTED, RELEASED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "reservation_id")
    private Long id;

    @Column(name = "transaction_id", nullable = false)
    private UUID transactionId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "qty", precision = 12, scale = 3, nullable = false)
    private BigDecimal qty;

    @Setter
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    public Reservation(UUID transactionId, Product product, BigDecimal qty, Status status) {
        this.transactionId = transactionId;
        this.product = product;
        this.qty = qty;
        this.status = status;
    }
}
