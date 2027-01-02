package sic.saga.demo.stock.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import sic.saga.demo.stock.entity.Product;
import sic.saga.demo.stock.entity.Reservation;
import sic.saga.demo.stock.entity.ReservationRequest;
import sic.saga.demo.stock.entity.Store;
import sic.saga.demo.stock.repository.ReservationRepository;
import sic.saga.demo.stock.repository.ReservationRequestRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Records what was asked of each store, in short transactions, so that nothing
 * is locked while the stock service waits for an answer. Because each attempt is
 * written before the store is asked, a crash can't lose track of a reservation.
 */
@Component
@Transactional
public class ReservationLog {

    private final ReservationRequestRepository requests;
    private final ReservationRepository reservations;

    public ReservationLog(ReservationRequestRepository requests, ReservationRepository reservations) {
        this.requests = requests;
        this.reservations = reservations;
    }

    /** Returns false when the transaction id was already used. */
    public boolean open(UUID tx) {
        return requests.insertIfAbsent(tx, ReservationRequest.Status.IN_PROGRESS.name()) == 1;
    }

    @Transactional(readOnly = true)
    public Optional<ReservationRequest.Status> status(UUID tx) {
        return requests.findById(tx).map(ReservationRequest::getStatus);
    }

    @Transactional(readOnly = true)
    public List<Reservation> reserved(UUID tx) {
        return reservations.findByTransaction(tx, Reservation.Status.RESERVED);
    }

    /** Empty when the transaction was released in the meantime, and the store must not be asked. */
    public Optional<Reservation> startAttempt(UUID tx, Store store, Product product, BigDecimal qty) {
        return requests.lock(tx)
                .filter(r -> r.getStatus() == ReservationRequest.Status.IN_PROGRESS)
                .map(r -> reservations.save(new Reservation(tx, store, product, qty)));
    }

    /** Does nothing if a release already arrived: the reservation then stays RELEASING. */
    public void finishAttempt(Reservation attempt, Reservation.Status result) {
        reservations.transition(attempt.getId(), Reservation.Status.PENDING, result);
    }

    /** Returns false when the transaction was released in the meantime. */
    public boolean complete(UUID tx) {
        return requests.transition(tx, ReservationRequest.Status.IN_PROGRESS, ReservationRequest.Status.RESERVED) == 1;
    }

    /** Ends the request without success and schedules the release of what was reserved. */
    public void reject(UUID tx) {
        if (requests.transition(tx, ReservationRequest.Status.IN_PROGRESS, ReservationRequest.Status.REJECTED) == 1) {
            reservations.markReleasing(tx);
        }
    }

    /**
     * Schedules the release of a transaction. An unknown id is recorded as released,
     * so a reserve that was delayed in the network can't take stock afterwards.
     */
    public void release(UUID tx) {
        if (requests.insertIfAbsent(tx, ReservationRequest.Status.RELEASED.name()) == 1) {
            return;
        }
        requests.lock(tx);
        requests.transition(tx, ReservationRequest.Status.IN_PROGRESS, ReservationRequest.Status.RELEASED);
        requests.transition(tx, ReservationRequest.Status.RESERVED, ReservationRequest.Status.RELEASED);
        reservations.markReleasing(tx);
    }

    @Transactional(readOnly = true)
    public List<Reservation> releasing() {
        return reservations.findByStatus(Reservation.Status.RELEASING);
    }

    public void released(Reservation reservation) {
        reservations.transition(reservation.getId(), Reservation.Status.RELEASING, Reservation.Status.RELEASED);
    }

    /** Requests interrupted by a crash of this service. */
    public void rejectAbandoned(Instant before) {
        requests.findAbandoned(before).forEach(r -> reject(r.getTransactionId()));
    }
}
