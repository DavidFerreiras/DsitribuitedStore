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
import java.time.Instant;
import java.util.UUID;

/** A stock change. Until it has {@code publishedAt} the stock service doesn't know about it. */
@Entity
@Table(name = "stock_movements", schema = "retail")
@Getter
@NoArgsConstructor
public class StockMovement {

    public enum Reason { SALE, ADJUSTMENT, ONLINE_RESERVATION, RESERVATION_RELEASE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "movement_id")
    private Long id;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "store_id", nullable = false)
    private Store store;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "qty_delta", precision = 12, scale = 3, nullable = false)
    private BigDecimal qtyDelta;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false)
    private Reason reason;

    @Column(name = "transaction_id")
    private UUID transactionId;

    /** The sale in this database, when the reason is SALE. */
    @Column(name = "ref_sale_id")
    private Long saleId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Setter
    @Column(name = "published_at")
    private Instant publishedAt;

    public StockMovement(Inventory inventory, BigDecimal qtyDelta, Reason reason, UUID transactionId, Long saleId) {
        this.eventId = UUID.randomUUID();
        this.store = inventory.getStore();
        this.product = inventory.getProduct();
        this.qtyDelta = qtyDelta;
        this.reason = reason;
        this.transactionId = transactionId;
        this.saleId = saleId;
        this.createdAt = Instant.now();
    }
}
