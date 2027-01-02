package sic.saga.demo.customer.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import sic.saga.demo.customer.exception.ApiException;
import sic.saga.demo.customer.model.CustomerView;
import sic.saga.demo.customer.model.LoginRequest;
import sic.saga.demo.customer.model.RegisterRequest;
import sic.saga.demo.customer.model.Session;
import sic.saga.demo.customer.service.CustomerService;
import sic.saga.demo.customer.service.TokenService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/customer-service")
public class CustomerController {

    private final CustomerService customers;
    private final TokenService tokens;
    private final byte[] apiKey;

    public CustomerController(CustomerService customers, TokenService tokens, @Value("${app.api-key}") String apiKey) {
        this.customers = customers;
        this.tokens = tokens;
        this.apiKey = apiKey.getBytes(StandardCharsets.UTF_8);
    }

    @Operation(summary = "Create an online account", description = "Also signs in. A customer already registered at a store needs the same e-mail and NIF.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Registered"),
            @ApiResponse(responseCode = "400", description = "Invalid data. 'code' says which"),
            @ApiResponse(responseCode = "409", description = "The e-mail or the NIF is already registered")
    })
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Session register(@RequestBody RegisterRequest request) {
        return customers.register(request);
    }

    @Operation(summary = "Sign in")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "'token' identifies the customer in the other requests"),
            @ApiResponse(responseCode = "401", description = "Wrong e-mail or password")
    })
    @PostMapping("/login")
    public Session login(@RequestBody LoginRequest request) {
        return customers.login(request);
    }

    @Operation(summary = "The customer that is signed in")
    @GetMapping("/me")
    public CustomerView me(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return customers.get(tokens.verify(authorization));
    }

    @Operation(summary = "All registered customers, of every store and online", description = "For headquarters: needs the API key.")
    @GetMapping("/customers")
    public List<CustomerView> all(@RequestHeader(value = "X-API-KEY", required = false) String key) {
        if (key == null || !MessageDigest.isEqual(apiKey, key.getBytes(StandardCharsets.UTF_8))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Missing or invalid API key");
        }
        return customers.all();
    }

    @GetMapping("/healthy")
    public Map<String, String> healthy() {
        return Collections.singletonMap("status", "Success");
    }
}
