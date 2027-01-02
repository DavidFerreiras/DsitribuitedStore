package sic.saga.demo.stock.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sic.saga.demo.stock.entity.Reservation;

import java.util.List;
import java.util.UUID;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    @Query("select r from Reservation r join fetch r.store join fetch r.product p "
            + "where r.transactionId = :tx and r.status = :status order by p.sku")
    List<Reservation> findByTransaction(@Param("tx") UUID tx, @Param("status") Reservation.Status status);

    @Query("select r from Reservation r join fetch r.store join fetch r.product "
            + "where r.status = :status order by r.id")
    List<Reservation> findByStatus(@Param("status") Reservation.Status status);

    @Modifying
    @Query("update Reservation r set r.status = :next where r.id = :id and r.status = :expected")
    int transition(@Param("id") Long id, @Param("expected") Reservation.Status expected,
                   @Param("next") Reservation.Status next);

    @Modifying
    @Query("update Reservation r set r.status = 'RELEASING' "
            + "where r.transactionId = :tx and r.status in ('PENDING', 'RESERVED')")
    int markReleasing(@Param("tx") UUID tx);
}
