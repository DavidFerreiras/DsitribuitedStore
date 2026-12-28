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

import sic.saga.demo.stock.service.StockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import sic.saga.demo.common.model.Result;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import lombok.extern.slf4j.Slf4j;

/**
 * This a simplified (not complete) version of what an stock service can be.
 * */
@Slf4j
@RestController
@RestControllerAdvice
public class StockServiceController {
   
    @Autowired
    private StockService _service;

    private static <T> ResponseEntity<String> getJSONResponseEntity(T entity) throws JsonProcessingException {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        ObjectMapper mapper = new ObjectMapper();
        // Disable the fail if object is empty. Otherwise generates an exception
        mapper.disable(SerializationFeature.FAIL_ON_EMPTY_BEANS);
        return new ResponseEntity<>(mapper.writeValueAsString(entity), headers, HttpStatus.OK);
    }

    @Operation(summary = "Get product stock")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successful operation",
                    content = @Content(schema = @Schema(implementation = sic.saga.demo.common.model.Result.class))),
            @ApiResponse(responseCode = "400", description = "Bad request")
    })
    @GetMapping("/stock-service/inventory/product")
    public ResponseEntity<String> productInventoryRequest(@PathVariable String productsku) throws Exception {
        // process the object
        log.info("GET:inventory/product {}", productsku);       
        return getJSONResponseEntity(_service.inventoryBySKU(productsku));

    }
 
    @Operation(summary = "Make Inventory movements betrween stores")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successful operation",
                    content = @Content(schema = @Schema(implementation = sic.saga.demo.common.model.Result.class))),
            @ApiResponse(responseCode = "400", description = "Bad request")
    })
    @GetMapping("/order-service/inventory/move")
    public ResponseEntity<String> createRequest(@RequestParam String sourceStoreCode, @RequestParam String destinStoreCode, @RequestParam String sku, @RequestParam Double quantity, @RequestParam String reason ) throws Exception {
       
        log.info("/order-service/inventory/move");  
        _service.stockMovement(sourceStoreCode, destinStoreCode, sku, quantity, reason);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        Result res = new Result("Success", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        return new ResponseEntity<>(new ObjectMapper().writeValueAsString(res), headers, HttpStatus.OK);
    }

}

