package sic.saga.demo.customer.model;

import lombok.Value;

import java.time.Instant;

/** Answer to a registration or a login. The token goes in the header "Authorization: Bearer ..." */
@Value
public class Session {
    String token;
    Instant expiresAt;
    CustomerView customer;
}
