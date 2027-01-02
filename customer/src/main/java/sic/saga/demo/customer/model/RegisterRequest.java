package sic.saga.demo.customer.model;

import lombok.Data;
import lombok.ToString;

@Data
public class RegisterRequest {
    private String name;
    private String email;
    @ToString.Exclude
    private String password;
    private String nif;
    private String phone;
    private String address;
}
