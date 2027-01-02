package sic.saga.demo.store.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import sic.saga.demo.store.entity.Product;
import sic.saga.demo.store.entity.Reservation;

import java.util.Optional;
import java.util.UUID;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {
    Optional<Reservation> findByTransactionIdAndProduct(UUID transactionId, Product product);
}
