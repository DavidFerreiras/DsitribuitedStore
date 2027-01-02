package sic.saga.demo.stock.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;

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

/**
 * An attempt to reserve one product at one location. The stock itself is held by
 * the location; this row only remembers where to send the release.
 */
@Entity
@Table(name = "reservations", schema = "retail")
@Getter
@NoArgsConstructor
public class Reservation {

    /**
     * PENDING: asked the store, no answer yet.
     * RELEASING: must be undone, and the store hasn't confirmed that yet.
     */
    public enum Status { PENDING, RESERVED, REJECTED, RELEASING, RELEASED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "reservation_id")
    private Long id;

    @Column(name = "transaction_id", nullable = false)
    private UUID transactionId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "store_id", nullable = false)
    private Store store;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "qty", precision = 12, scale = 3, nullable = false)
    private BigDecimal qty;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    public Reservation(UUID transactionId, Store store, Product product, BigDecimal qty) {
        this.transactionId = transactionId;
        this.store = store;
        this.product = product;
        this.qty = qty;
        this.status = Status.PENDING;
    }
}
