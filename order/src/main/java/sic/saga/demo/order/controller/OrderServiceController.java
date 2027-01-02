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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import sic.saga.demo.order.model.OrderMessage;
import sic.saga.demo.order.model.OrderResult;
import sic.saga.demo.order.service.OrderService;

/**
 * Online sales. Each order runs an orchestrated saga (see OrderService).
 * */
@RestController
public class OrderServiceController {
    private Logger __logger = LoggerFactory.getLogger(getClass());
    @Autowired
    private OrderService _service;

    @Operation(summary = "Create an online order: reserve the stock and pay")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Order completed. 'allocations' says where each product comes from"),
            @ApiResponse(responseCode = "409", description = "Order not completed: no stock, payment refused, or a service is unavailable")
    })
    @PostMapping("/order-service/create")
    public ResponseEntity<OrderResult> createRequest(@RequestBody OrderMessage order) {
        __logger.info("POST:order {}", order.getItemLists());
        OrderResult result = _service.doSaga(order);
        return ResponseEntity.status("Success".equals(result.getStatus()) ? HttpStatus.OK : HttpStatus.CONFLICT).body(result);
    }

    @Operation(summary = "State of an order")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Current state of the saga"),
            @ApiResponse(responseCode = "404", description = "Unknown order")
    })
    @GetMapping("/order-service/{sagaId}")
    public ResponseEntity<OrderResult> getRequest(@PathVariable String sagaId) {
        OrderResult result = _service.getSaga(sagaId);
        return result == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(result);
    }

}
