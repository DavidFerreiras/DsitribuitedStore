package sic.saga.demo.stock.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sic.saga.demo.stock.entity.ReservationRequest;

import javax.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReservationRequestRepository extends JpaRepository<ReservationRequest, UUID> {

    @Modifying
    @Query(value = "INSERT INTO retail.reservation_requests (transaction_id, status) "
            + "VALUES (:tx, :status) ON CONFLICT DO NOTHING", nativeQuery = true)
    int insertIfAbsent(@Param("tx") UUID tx, @Param("status") String status);

    @Modifying
    @Query("update ReservationRequest r set r.status = :next where r.transactionId = :tx and r.status = :expected")
    int transition(@Param("tx") UUID tx, @Param("expected") ReservationRequest.Status expected,
                   @Param("next") ReservationRequest.Status next);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ReservationRequest r where r.transactionId = :tx")
    Optional<ReservationRequest> lock(@Param("tx") UUID tx);

    @Query(value = "SELECT * FROM retail.reservation_requests "
            + "WHERE status = 'IN_PROGRESS' AND created_at < :before", nativeQuery = true)
    List<ReservationRequest> findAbandoned(@Param("before") Instant before);
}
