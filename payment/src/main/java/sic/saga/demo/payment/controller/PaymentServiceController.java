package sic.saga.demo.payment.controller;

import com.sun.xml.bind.v2.TODO;
import sic.saga.demo.payment.model.PaymentMessage;
import sic.saga.demo.payment.model.Result;
import sic.saga.demo.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;


import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;


import com.fasterxml.jackson.databind.ObjectMapper;


@RestController
@RestControllerAdvice
public class PaymentServiceController {
    private Logger __logger = LoggerFactory.getLogger(getClass());
    private PaymentService paymentService;

    @Autowired
    public PaymentServiceController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @Operation(summary = "Handle a payment request")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successful payment operation",
                    content = @Content(schema = @Schema(implementation = Result.class))),
            @ApiResponse(responseCode = "400", description = "Bad request"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @PostMapping("/payment-service/pay")
    public ResponseEntity<String> paymentRequest(@RequestBody PaymentMessage payment) throws Exception {
        // process the object
        __logger.info("POST:pay {}", payment);

        issuePayment(payment,1);


        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        Result res = new Result("Success", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        return new ResponseEntity<>(new ObjectMapper().writeValueAsString(res), headers, HttpStatus.OK);
    }

    private void issuePayment(PaymentMessage payment, int signal) {
        paymentService.createPayment(payment.getCardid(), (signal==1)?payment.getAmount():payment.getAmount().negate(), payment.getIssuer(), payment.getTransaction());
    }

    @Operation(summary = "Handle a refund request")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successful refund operation",
                    content = @Content(schema = @Schema(implementation = Result.class))),
            @ApiResponse(responseCode = "400", description = "Bad request"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @PostMapping("/payment-service/refund")
    public ResponseEntity<String> refundRequest(@RequestBody PaymentMessage payment) throws Exception {

        __logger.info("POST:refund {}", payment);

        issuePayment(payment,-1);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        Result res = new Result("Success", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        return new ResponseEntity<>(new ObjectMapper().writeValueAsString(res), headers, HttpStatus.OK);
    }


}

