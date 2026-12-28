package sic.saga.demo.payment.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/payment-service/healthy")
public class HealthCheckController {

    private Logger __logger = LoggerFactory.getLogger(getClass());

    @GetMapping
    public void healthCheck() {
        __logger.info("Payment health check called. Status OK.");
    }

}