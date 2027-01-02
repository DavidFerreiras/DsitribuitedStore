package sic.saga.demo.store.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import sic.saga.demo.store.model.Customer;
import sic.saga.demo.store.service.CustomerService;

import java.util.List;

/** Customers of this store. Works offline, like the sales. */
@RestController
@RequestMapping("/store-service/customers")
public class CustomerController {

    private final CustomerService customers;

    public CustomerController(CustomerService customers) {
        this.customers = customers;
    }

    @Operation(summary = "Register a customer at the store", description = "Headquarters knows about it after the synchronisation.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Registered. 'customerId' is used in the sales of this store"),
            @ApiResponse(responseCode = "400", description = "Invalid data, or already registered"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Customer register(@RequestBody Customer customer) {
        return customers.register(customer);
    }

    @Operation(summary = "Customers known by this store")
    @GetMapping
    public List<Customer> all() {
        return customers.all();
    }
}
