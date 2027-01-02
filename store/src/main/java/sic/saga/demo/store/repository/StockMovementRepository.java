package sic.saga.demo.store.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import sic.saga.demo.store.entity.StockMovement;

import java.util.List;
import java.util.UUID;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    boolean existsByTransactionIdAndReason(UUID transactionId, StockMovement.Reason reason);

    List<StockMovement> findTop100ByPublishedAtIsNullOrderById();
}
