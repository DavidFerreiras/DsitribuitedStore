/*
MIT License

Copyright (c) 2025, Nuno Datia, ISEL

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
package sic.saga.demo.stock.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import sic.saga.demo.stock.model.CatalogProduct;
import sic.saga.demo.stock.model.ReserveStockRequest;
import sic.saga.demo.stock.model.ReserveStockResult;
import sic.saga.demo.stock.model.StockView;
import sic.saga.demo.stock.service.StockService;

import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/stock-service")
public class StockServiceController {

    private final StockService _service;

    public StockServiceController(StockService service) {
        this._service = service;
    }

    @Operation(summary = "Products sold online, with the price including VAT")
    @GetMapping("/catalog")
    public List<CatalogProduct> catalog() {
        return _service.catalog();
    }

    @Operation(summary = "One product of the online catalogue")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "The product"),
            @ApiResponse(responseCode = "404", description = "Unknown product, or not sold online")
    })
    @GetMapping("/catalog/{sku}")
    public CatalogProduct catalogProduct(@PathVariable String sku) {
        return _service.catalogProduct(sku);
    }

    @Operation(summary = "GetStockPorProduto: stock of a product at every location",
            description = "Returns the last synchronised stock. With live=true the stores are asked through their queues.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Stock per location"),
            @ApiResponse(responseCode = "404", description = "Unknown product"),
            @ApiResponse(responseCode = "503", description = "live=true and the message broker is unavailable")
    })
    @GetMapping("/inventory/product/{sku}")
    public List<StockView> stockByProduct(@PathVariable String sku, @RequestParam(defaultValue = "false") boolean live) {
        log.info("GET:inventory/product {} live={}", sku, live);
        return _service.stockByProduct(sku, live);
    }

    @Operation(summary = "GetStockPorLoja: stock of every product at a location",
            description = "Returns the last synchronised stock. With live=true the store is asked through its queue.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Stock per product"),
            @ApiResponse(responseCode = "404", description = "Unknown store"),
            @ApiResponse(responseCode = "503", description = "live=true and the message broker is unavailable")
    })
    @GetMapping("/inventory/store/{code}")
    public List<StockView> stockByStore(@PathVariable String code, @RequestParam(defaultValue = "false") boolean live) {
        log.info("GET:inventory/store {} live={}", code, live);
        return _service.stockByStore(code, live);
    }

    @Operation(summary = "ReserveStock: reserve all the products of an order, or none",
            description = "Headquarters first, then the store with the most stock. Repeating a transactionId returns the first answer.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "'reserved' says yes or no, 'allocations' says where"),
            @ApiResponse(responseCode = "400", description = "Invalid request"),
            @ApiResponse(responseCode = "404", description = "Unknown product"),
            @ApiResponse(responseCode = "409", description = "The same transaction is still being processed"),
            @ApiResponse(responseCode = "503", description = "The message broker is unavailable")
    })
    @PostMapping("/reservations")
    public ReserveStockResult reserve(@RequestBody ReserveStockRequest request) {
        log.info("POST:reservations {}", request);
        return _service.reserve(request);
    }

    @Operation(summary = "State of a reservation")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Current state"),
            @ApiResponse(responseCode = "404", description = "Unknown transaction")
    })
    @GetMapping("/reservations/{transactionId}")
    public ReserveStockResult reservation(@PathVariable UUID transactionId) {
        return _service.reservation(transactionId);
    }

    @Operation(summary = "Release a reservation (saga compensation)",
            description = "Accepted at once and repeatable. Each store is told in the background until it confirms.")
    @ApiResponse(responseCode = "202", description = "The release is registered")
    @DeleteMapping("/reservations/{transactionId}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void release(@PathVariable UUID transactionId) {
        log.info("DELETE:reservations {}", transactionId);
        _service.release(transactionId);
    }
}
