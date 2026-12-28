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

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.SerializationFeature;
import sic.saga.demo.store.entity.Inventory;
import sic.saga.demo.store.entity.Price;
import sic.saga.demo.store.entity.Store;
import sic.saga.demo.store.entity.Product;
import sic.saga.demo.store.model.Result;

import sic.saga.demo.store.model.InventoryMovement;
import sic.saga.demo.store.service.StoreService;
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
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.ObjectMapper;

@RestController
@RestControllerAdvice
public class StockServiceController {
    private Logger __logger = LoggerFactory.getLogger(getClass());
    private StoreService storeService;

    @Autowired
    public StockServiceController(StoreService storeService) {
        this.storeService = storeService;
    }

    /**
     * Helper methods
     */
    private Price getPrice(String code, String sku) {
        Store s = storeService.getStore(code);
        Product p = storeService.getProduct(sku);
        return storeService.getPrice(s, p);
    }

    private static <T> ResponseEntity<String> getJSONResponseEntity(T entity) throws JsonProcessingException {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        ObjectMapper mapper = new ObjectMapper();
        mapper.disable(SerializationFeature.FAIL_ON_EMPTY_BEANS);
        return new ResponseEntity<>(mapper.writeValueAsString(entity), headers, HttpStatus.OK);
    }

    @Operation(summary = "Get information from a store.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successful payment operation",
                    content = @Content(schema = @Schema(implementation = Store.class))),
            @ApiResponse(responseCode = "400", description = "Bad request"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @GetMapping("/store-service/store")
    public ResponseEntity<String> storeRequest(@RequestParam String code) throws Exception {
        __logger.info("GET:store {}", code);
        return getJSONResponseEntity(storeService.getStore(code));
    }

    @Operation(summary = "Get information of a product.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successful payment operation",
                    content = @Content(schema = @Schema(implementation = Product.class))),
            @ApiResponse(responseCode = "400", description = "Bad request"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @GetMapping("/store-service/product")
    public ResponseEntity<String> productRequest(@RequestParam String sku) throws Exception {
        __logger.info("GET:product {}", sku);
        return getJSONResponseEntity(storeService.getProduct(sku));
    }

    @Operation(summary = "Get inventory from a store.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successful payment operation",
                    content = @Content(schema = @Schema(implementation = Inventory.class))),
            @ApiResponse(responseCode = "400", description = "Bad request"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @GetMapping("/store-service/inventory/store")
    public ResponseEntity<String> inventoryStoreRequest(@RequestParam String code) throws Exception {
        __logger.info("GET:store {} inventory ", code);

        Store s = storeService.getStore(code);
        List<Inventory> lv = storeService.getInventoryFromStore(s);
        __logger.info("GET:store inventory list size {}", lv.size());

        return getJSONResponseEntity(lv);
    }

    @Operation(summary = "Get Price from a store.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successful payment operation",
                    content = @Content(schema = @Schema(implementation = Price.class))),
            @ApiResponse(responseCode = "400", description = "Bad request"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @GetMapping("/store-service/price")
    public ResponseEntity<String> priceProductStore(@RequestParam String code, @RequestParam String sku) throws Exception {
        __logger.info("GET:price of product {} in store {}", sku, code);
        return getJSONResponseEntity(getPrice(code, sku));
    }

    @Operation(summary = "Get the prices for a set of products")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successful refund operation",
                    content = @Content(schema = @Schema(implementation = Price.class))),
            @ApiResponse(responseCode = "400", description = "Bad request"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @PostMapping("/store-service/price/list")
    public ResponseEntity<String> priceListRequest(@RequestBody List<String> skus, @RequestParam String code) throws Exception {
        __logger.info("POST:products prices {}", skus);

        List<Price> lp = new ArrayList<>(skus.size());
        for (String p : skus) {
            lp.add(getPrice(code, p));
        }

        return getJSONResponseEntity(lp);
    }

    @Operation(summary = "Update the stock for a set of products")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successful refund operation",
                    content = @Content(schema = @Schema(implementation = Result.class))),
            @ApiResponse(responseCode = "400", description = "Bad request"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @PostMapping("/store-service/inventory")
    public ResponseEntity<String> inventoryUpdate(@RequestBody List<InventoryMovement> lstInventory) throws Exception {

        __logger.info("POST:inventory update");
        storeService.updateInventory(lstInventory);
        return getJSONResponseEntity(new Result("Success", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)));
    }

}

