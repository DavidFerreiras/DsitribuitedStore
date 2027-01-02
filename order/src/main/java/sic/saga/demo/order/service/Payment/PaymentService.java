package sic.saga.demo.order.service.Payment;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import sic.saga.demo.order.model.OrderMessage;
import sic.saga.demo.order.service.Payment.DTO.PaymentMessage;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class PaymentService {

    private final RestTemplate restTemplate;
    private final String paymentBaseUrl;
    private final String apiKey;
    private final String apiKeyHeader;
    private Logger __logger = LoggerFactory.getLogger(getClass());

    public PaymentService(RestTemplate restTemplate,
                          @Value("${services.payment.url}") String paymentBaseUrl,
                          @Value("${services.payment.api-key}") String apiKey,
                          @Value("${services.payment.api-key-header}") String apiKeyHeader) {
        this.restTemplate = restTemplate;
        this.paymentBaseUrl = paymentBaseUrl;
        this.apiKey = apiKey;
        this.apiKeyHeader = apiKeyHeader;
    }

    private HttpEntity<PaymentMessage> authenticated(PaymentMessage payment) {
        HttpHeaders headers = new HttpHeaders();
        headers.set(apiKeyHeader, apiKey);
        return new HttpEntity<>(payment, headers);
    }

    private PaymentMessage toPaymentMessage(OrderMessage order, String uuid) {
        BigDecimal total = order.getItemLists().stream()
                .map(i -> BigDecimal.valueOf(i.getUnitPrice()).multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        return new PaymentMessage(
                order.getCardid(),
                total,
                order.getIssuer(),
                uuid
        );
    }

    public void pay(OrderMessage order, String uuid) {
        PaymentMessage payment = toPaymentMessage(order, uuid);
        __logger.info("Issuing payment: amount={} tx={}", payment.getAmount(), payment.getTransaction());
        ResponseEntity<String> response = restTemplate.postForEntity(
                paymentBaseUrl + "/payment-service/pay",
                authenticated(payment),
                String.class
        );

        if (!response.getStatusCode().is2xxSuccessful()) {
            throw new RuntimeException("Payment failed with status: " + response.getStatusCode());
        }
    }

    /**
     * Returns the money of a transaction. Used also when it isn't known if the
     * payment was made, so "nothing to refund" (400) is a normal answer.
     */
    public void refund(OrderMessage order, String uuid) {
        PaymentMessage payment = toPaymentMessage(order, uuid);
        __logger.info("Issuing refund: amount={} tx={}", payment.getAmount(), payment.getTransaction());
        try {
            restTemplate.postForEntity(
                    paymentBaseUrl + "/payment-service/refund",
                    authenticated(payment),
                    String.class
            );
        } catch (HttpClientErrorException.BadRequest e) {
            __logger.info("Nothing to refund for tx={}", uuid);
        }
    }
}
