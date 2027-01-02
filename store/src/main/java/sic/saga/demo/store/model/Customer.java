package sic.saga.demo.store.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A customer of this store. {@code customerId} is the number in this database, used in the sales. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Customer {
    private Long customerId;
    private String nif;
    private String name;
    private String email;
    private String phone;
    private String address;
}
