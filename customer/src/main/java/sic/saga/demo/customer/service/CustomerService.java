package sic.saga.demo.customer.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sic.saga.demo.customer.config.MessagingConfig;
import sic.saga.demo.customer.entity.Customer;
import sic.saga.demo.customer.exception.ApiException;
import sic.saga.demo.customer.messaging.CustomerEvent;
import sic.saga.demo.customer.model.CustomerView;
import sic.saga.demo.customer.model.LoginRequest;
import sic.saga.demo.customer.model.RegisterRequest;
import sic.saga.demo.customer.model.Session;
import sic.saga.demo.customer.repository.CustomerRepository;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@Transactional
public class CustomerService {

    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
    private static final Pattern NIF = Pattern.compile("\\d{9}");
    private static final Pattern PHONE = Pattern.compile("\\+?[\\d ]{9,19}");

    private final Logger __logger = LoggerFactory.getLogger(getClass());
    private final CustomerRepository customers;
    private final TokenService tokens;
    private final PasswordEncoder passwords = new BCryptPasswordEncoder();
    /** Compared when the e-mail doesn't exist, so that the answer takes the same time. */
    private final String unusedHash = passwords.encode(UUID.randomUUID().toString());

    public CustomerService(CustomerRepository customers, TokenService tokens) {
        this.customers = customers;
        this.tokens = tokens;
    }

    public Session register(RegisterRequest request) {
        String name = required(request.getName(), "NAME_REQUIRED", "The name is required");
        String email = email(request.getEmail());
        String nif = optional(request.getNif(), NIF, "INVALID_NIF", "The NIF has 9 digits");
        String phone = optional(request.getPhone(), PHONE, "INVALID_PHONE", "Invalid phone number");
        String password = request.getPassword();
        // BCrypt ignores what is after 72 bytes
        if (password == null || password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw invalid("INVALID_PASSWORD", "The password needs 8 to 72 characters");
        }

        Customer customer = customers.findByEmail(email).map(known -> openAccount(known, nif)).orElseGet(Customer::new);
        if (nif != null && customers.findByNif(nif).filter(other -> !other.getId().equals(customer.getId())).isPresent()) {
            throw alreadyRegistered();
        }
        customer.setName(name);
        customer.setEmail(email);
        customer.setNif(nif);
        customer.setPhone(phone);
        customer.setAddress(blankToNull(request.getAddress()));
        customer.setPasswordHash(passwords.encode(password));
        customers.saveAndFlush(customer);
        __logger.info("Customer {} registered online", customer.getId());
        return session(customer);
    }

    /**
     * A customer registered at a store can open an online account with the same
     * e-mail, if the NIF is also the same. The e-mail alone isn't enough, because
     * nobody has confirmed that it belongs to who is registering.
     */
    private Customer openAccount(Customer known, String nif) {
        if (known.hasAccount() || known.getNif() == null || !known.getNif().equals(nif)) {
            throw alreadyRegistered();
        }
        return known;
    }

    @Transactional(readOnly = true)
    public Session login(LoginRequest request) {
        String email = request.getEmail() == null ? "" : request.getEmail().trim().toLowerCase(Locale.ROOT);
        String password = request.getPassword() == null ? "" : request.getPassword();
        Optional<Customer> customer = customers.findByEmail(email).filter(Customer::hasAccount);
        // The same answer for an unknown e-mail and for a wrong password
        if (!passwords.matches(password, customer.map(Customer::getPasswordHash).orElse(unusedHash)) || !customer.isPresent()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "WRONG_CREDENTIALS", "Wrong e-mail or password");
        }
        return session(customer.get());
    }

    @Transactional(readOnly = true)
    public CustomerView get(UUID id) {
        return customers.findById(id).map(CustomerView::of)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Sign in first"));
    }

    @Transactional(readOnly = true)
    public List<CustomerView> all() {
        return customers.findAllByOrderByName().stream().map(CustomerView::of).collect(Collectors.toList());
    }

    /** Customers registered at the stores arrive here, even if the store was offline at the time. */
    @RabbitListener(queues = MessagingConfig.CUSTOMERS_QUEUE)
    public void onCustomerRegistered(CustomerEvent e) {
        try {
            String email = e.getEmail() == null ? null : e.getEmail().trim().toLowerCase(Locale.ROOT);
            if (customers.insertIfUnknown(e.getNif(), e.getName(), email, e.getPhone(), e.getAddress(), e.getStoreCode(), e.getCreatedAt()) == 1) {
                __logger.info("New customer received from {}", e.getStoreCode());
            }
        } catch (DataIntegrityViolationException ex) {
            throw new AmqpRejectAndDontRequeueException("Invalid customer from " + e.getStoreCode(), ex);
        }
    }

    private Session session(Customer customer) {
        Instant expiration = tokens.expiration();
        return new Session(tokens.issue(customer, expiration), expiration, CustomerView.of(customer));
    }

    private static String email(String value) {
        String email = required(value, "INVALID_EMAIL", "The e-mail is required").toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(email).matches()) {
            throw invalid("INVALID_EMAIL", "Invalid e-mail");
        }
        return email;
    }

    private static String required(String value, String code, String message) {
        if (blankToNull(value) == null) {
            throw invalid(code, message);
        }
        return value.trim();
    }

    private static String optional(String value, Pattern format, String code, String message) {
        String trimmed = blankToNull(value);
        if (trimmed != null && !format.matcher(trimmed).matches()) {
            throw invalid(code, message);
        }
        return trimmed;
    }

    private static String blankToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static ApiException invalid(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    private static ApiException alreadyRegistered() {
        return new ApiException(HttpStatus.CONFLICT, "ALREADY_REGISTERED", "The e-mail or the NIF is already registered");
    }
}
