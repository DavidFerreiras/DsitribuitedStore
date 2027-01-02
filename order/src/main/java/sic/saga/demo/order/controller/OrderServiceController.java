/*
MIT License

Copyright (c) 2025-2026, Nuno Datia, ISEL

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
*/
package sic.saga.demo.order.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sic.saga.demo.order.model.OrderMessage;
import sic.saga.demo.order.model.OrderResult;
import sic.saga.demo.order.model.OrderSummary;
import sic.saga.demo.order.service.CustomerTokens;
import sic.saga.demo.order.service.OrderService;

import java.util.List;
import java.util.UUID;

/**
 * Online sales. Each order runs an orchestrated saga (see OrderService).
 * */
@RestController
@RequestMapping("/order-service")
public class OrderServiceController {
    private final Logger __logger = LoggerFactory.getLogger(getClass());
    private final OrderService _service;
    private final CustomerTokens _tokens;

    public OrderServiceController(OrderService service, CustomerTokens tokens) {
        this._service = service;
        this._tokens = tokens;
    }

    @Operation(summary = "Create an online order: reserve the stock and pay",
            description = "Needs 'Authorization: Bearer token'. The prices come from the catalogue, not from the request.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Order completed. 'allocations' says where each product comes from"),
            @ApiResponse(responseCode = "400", description = "Invalid order"),
            @ApiResponse(responseCode = "401", description = "No customer is signed in"),
            @ApiResponse(responseCode = "409", description = "Order not completed: no stock, payment refused, or a service is unavailable"),
            @ApiResponse(responseCode = "503", description = "The catalogue is unavailable. The order wasn't started")
    })
    @PostMapping("/create")
    public ResponseEntity<OrderResult> createRequest(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                                     @RequestBody OrderMessage order) {
        UUID customer = _tokens.customer(authorization);
        __logger.info("POST:order of customer {}", customer);
        OrderResult result = _service.doSaga(order, customer);
        return ResponseEntity.status("Success".equals(result.getStatus()) ? HttpStatus.OK : HttpStatus.CONFLICT).body(result);
    }

    @Operation(summary = "Orders of the customer that is signed in, newest first")
    @GetMapping("/orders")
    public List<OrderSummary> orders(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return _service.orders(_tokens.customer(authorization));
    }

    @Operation(summary = "State of an order of the customer that is signed in")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Current state of the saga"),
            @ApiResponse(responseCode = "401", description = "No customer is signed in"),
            @ApiResponse(responseCode = "404", description = "Unknown order, or of another customer")
    })
    @GetMapping("/{sagaId}")
    public ResponseEntity<OrderResult> getRequest(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                                  @PathVariable String sagaId) {
        OrderResult result = _service.getSaga(sagaId, _tokens.customer(authorization));
        return result == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(result);
    }

}
