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
package sic.saga.demo.store.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import sic.saga.demo.store.model.InventoryMovement;
import sic.saga.demo.store.model.Result;
import sic.saga.demo.store.model.SaleRequest;
import sic.saga.demo.store.service.InventoryService;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Operations that change the stock of this store. They use only the local
 * database, so they work without the stock service and without the broker.
 */
@RestController
public class StockServiceController {
    private final Logger __logger = LoggerFactory.getLogger(getClass());
    private final InventoryService inventoryService;

    public StockServiceController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @Operation(summary = "Sell products at the store", description = "Repeating a saleId doesn't sell twice.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Sold"),
            @ApiResponse(responseCode = "400", description = "Invalid request, not enough stock, or this is headquarters"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @PostMapping("/store-service/sale")
    public Result sale(@RequestBody SaleRequest sale) {
        __logger.info("POST:sale {}", sale);
        inventoryService.sell(sale);
        return success();
    }

    @Operation(summary = "Update the stock for a set of products",
            description = "A positive quantity leaves the store and a negative one enters it.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Updated"),
            @ApiResponse(responseCode = "400", description = "Bad request"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @PostMapping("/store-service/inventory")
    public Result inventoryUpdate(@RequestBody List<InventoryMovement> lstInventory) {
        __logger.info("POST:inventory update");
        inventoryService.adjust(lstInventory);
        return success();
    }

    private static Result success() {
        return new Result("Success", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
    }
}
