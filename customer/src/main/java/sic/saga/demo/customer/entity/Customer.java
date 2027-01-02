package sic.saga.demo.customer.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "customers")
@Getter
@Setter
@NoArgsConstructor
public class Customer {

    public static final String ONLINE = "ONLINE";

    @Id
    @Column(name = "customer_id")
    private UUID id = UUID.randomUUID();

    private String nif;
    private String name;
    private String email;
    private String phone;
    private String address;

    @Column(name = "password_hash")
    private String passwordHash;

    @Column(name = "registered_at")
    private String registeredAt = ONLINE;

    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    public boolean hasAccount() {
        return passwordHash != null;
    }
}
