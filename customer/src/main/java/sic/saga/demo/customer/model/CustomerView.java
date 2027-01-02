package sic.saga.demo.customer.model;

import lombok.Value;
import sic.saga.demo.customer.entity.Customer;

import java.time.Instant;
import java.util.UUID;

/** A customer as shown outside this service: never with the password. */
@Value
public class CustomerView {
    UUID customerId;
    String name;
    String email;
    String nif;
    String phone;
    String address;
    String registeredAt;
    boolean onlineAccount;
    Instant createdAt;

    public static CustomerView of(Customer c) {
        return new CustomerView(c.getId(), c.getName(), c.getEmail(), c.getNif(), c.getPhone(), c.getAddress(),
                c.getRegisteredAt(), c.hasAccount(), c.getCreatedAt());
    }
}
