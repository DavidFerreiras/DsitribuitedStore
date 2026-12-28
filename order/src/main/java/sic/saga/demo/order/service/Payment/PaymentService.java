package sic.saga.demo.order.service.Payment;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import sic.saga.demo.order.model.OrderMessage;
import sic.saga.demo.order.service.Payment.DTO.PaymentMessage;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class PaymentService {

    private final RestTemplate restTemplate;
    private final String paymentBaseUrl;
    private Logger __logger = LoggerFactory.getLogger(getClass());

    public PaymentService(RestTemplate restTemplate,
                          @Value("${services.payment.url}") String paymentBaseUrl) {
        this.restTemplate = restTemplate;
        this.paymentBaseUrl = paymentBaseUrl;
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
        __logger.info("Issuing payment: card={} amount={} tx={}", payment.getCardid(), payment.getAmount(), payment.getTransaction());
        ResponseEntity<String> response = restTemplate.postForEntity(
                paymentBaseUrl + "/payment-service/pay",
                payment,
                String.class
        );

        if (!response.getStatusCode().is2xxSuccessful()) {
            throw new RuntimeException("Payment failed with status: " + response.getStatusCode());
        }
    }

    public void refund(OrderMessage order, String uuid) {
        PaymentMessage payment = toPaymentMessage(order, uuid);
        __logger.info("Issuing refund: card={} amount={} tx={}", payment.getCardid(), payment.getAmount(), payment.getTransaction());
        ResponseEntity<String> response = restTemplate.postForEntity(
                paymentBaseUrl + "/payment-service/refund",
                payment,
                String.class
        );
        if (!response.getStatusCode().is2xxSuccessful()) {
            throw new RuntimeException("Refund failed with status: " + response.getStatusCode());
        }
    }
}
