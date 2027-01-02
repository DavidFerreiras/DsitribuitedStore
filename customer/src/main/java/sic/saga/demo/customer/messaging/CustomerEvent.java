package sic.saga.demo.customer.messaging;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** A customer registered at a store. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CustomerEvent {
    private String storeCode;
    private String nif;
    private String name;
    private String email;
    private String phone;
    private String address;
    private Instant createdAt;
}
