package sic.saga.demo.store.service;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sic.saga.demo.store.config.StoreProperties;
import sic.saga.demo.store.exception.StoreException;
import sic.saga.demo.store.messaging.CustomerEvent;
import sic.saga.demo.store.model.Customer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Customers registered at this store. Uses only the local database, so it works
 * offline. Each one is later sent to the customer service, like the stock.
 */
@Service
@Transactional
public class CustomerService {

    private final JdbcTemplate jdbc;
    private final StoreProperties properties;

    public CustomerService(JdbcTemplate jdbc, StoreProperties properties) {
        this.jdbc = jdbc;
        this.properties = properties;
    }

    public Customer register(Customer c) {
        if (blankToNull(c.getName()) == null) {
            throw new StoreException("The name is required");
        }
        String nif = blankToNull(c.getNif());
        String email = blankToNull(c.getEmail());
        if (nif == null && email == null) {
            throw new StoreException("The NIF or the e-mail is required");
        }
        if (nif != null && !nif.matches("\\d{9}")) {
            throw new StoreException("The NIF has 9 digits");
        }
        try {
            c.setCustomerId(jdbc.queryForObject("INSERT INTO retail.customers (nif, name, email, phone, address) "
                            + "VALUES (?, ?, ?, ?, ?) RETURNING customer_id", Long.class, nif, c.getName().trim(),
                    email == null ? null : email.toLowerCase(Locale.ROOT), blankToNull(c.getPhone()), blankToNull(c.getAddress())));
            return c;
        } catch (DuplicateKeyException e) {
            throw new StoreException("The e-mail or the NIF is already registered");
        }
    }

    @Transactional(readOnly = true)
    public List<Customer> all() {
        return jdbc.query("SELECT customer_id, nif, name, email, phone, address FROM retail.customers ORDER BY name",
                new BeanPropertyRowMapper<>(Customer.class));
    }

    /** The oldest customers not yet sent, by id. */
    @Transactional(readOnly = true)
    public Map<Long, CustomerEvent> unpublished() {
        Map<Long, CustomerEvent> events = new LinkedHashMap<>();
        jdbc.query("SELECT * FROM retail.customers WHERE published_at IS NULL ORDER BY customer_id LIMIT 100", row -> {
            events.put(row.getLong("customer_id"), new CustomerEvent(properties.getCode(), row.getString("nif"), row.getString("name"),
                    row.getString("email"), row.getString("phone"), row.getString("address"), row.getTimestamp("created_at").toInstant()));
        });
        return events;
    }

    public void markPublished(Long customerId) {
        jdbc.update("UPDATE retail.customers SET published_at = now() WHERE customer_id = ?", customerId);
    }

    private static String blankToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}
