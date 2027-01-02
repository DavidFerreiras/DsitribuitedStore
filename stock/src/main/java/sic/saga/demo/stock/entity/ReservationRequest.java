package sic.saga.demo.stock.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.Id;
import javax.persistence.Table;
import java.util.UUID;

/** The ReserveStock request of one order transaction. */
@Entity
@Table(name = "reservation_requests", schema = "retail")
@Getter
@NoArgsConstructor
public class ReservationRequest {

    public enum Status { IN_PROGRESS, RESERVED, REJECTED, RELEASED }

    @Id
    @Column(name = "transaction_id")
    private UUID transactionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;
}
