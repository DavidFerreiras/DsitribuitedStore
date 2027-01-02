package sic.saga.demo.customer.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sic.saga.demo.customer.entity.Customer;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    Optional<Customer> findByEmail(String email);

    Optional<Customer> findByNif(String nif);

    List<Customer> findAllByOrderByName();

    /** A customer already known, by e-mail or NIF, stays as it is: the same one can register at several stores. */
    @Modifying
    @Query(value = "INSERT INTO customers (nif, name, email, phone, address, registered_at, created_at) "
            + "VALUES (CAST(:nif AS TEXT), :name, CAST(:email AS TEXT), CAST(:phone AS TEXT), CAST(:address AS TEXT), :store, :at) ON CONFLICT DO NOTHING", nativeQuery = true)
    int insertIfUnknown(@Param("nif") String nif, @Param("name") String name, @Param("email") String email,
                        @Param("phone") String phone, @Param("address") String address,
                        @Param("store") String store, @Param("at") Instant at);
}
