package sic.saga.demo.customer.model;

import lombok.Data;
import lombok.ToString;

@Data
public class LoginRequest {
    private String email;
    @ToString.Exclude
    private String password;
}
