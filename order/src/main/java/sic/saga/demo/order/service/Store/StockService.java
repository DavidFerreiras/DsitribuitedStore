package sic.saga.demo.order.service.Store;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import sic.saga.demo.order.model.OrderMessage;
import sic.saga.demo.order.service.Store.DTO.CatalogProduct;
import sic.saga.demo.order.service.Store.DTO.ReservationRequest;
import sic.saga.demo.order.service.Store.DTO.ReservationResponse;

import java.math.BigDecimal;
import java.util.stream.Collectors;

/** Client of the stock service, which decides where the stock comes from. */
@Service
public class StockService {

    private final RestTemplate restTemplate;
    private final String reservationsUrl;
    private final String catalogUrl;
    private final Logger __logger = LoggerFactory.getLogger(getClass());

    public StockService(RestTemplate restTemplate,
                        @Value("${services.stock.url}") String stockBaseUrl) {
        this.restTemplate = restTemplate;
        this.reservationsUrl = stockBaseUrl + "/stock-service/reservations";
        this.catalogUrl = stockBaseUrl + "/stock-service/catalog/{sku}";
    }

    /** Returns null when the product doesn't exist or isn't sold online. */
    public CatalogProduct product(String sku) {
        try {
            return restTemplate.getForObject(catalogUrl, CatalogProduct.class, sku);
        } catch (HttpClientErrorException.NotFound e) {
            return null;
        }
    }

    public ReservationResponse reserveStock(String transactionId, OrderMessage order) {
        __logger.info("Reserving stock for transaction {}", transactionId);
        ReservationRequest request = new ReservationRequest(transactionId, order.getItemLists().stream()
                .map(i -> new ReservationRequest.Item(i.getSku(), BigDecimal.valueOf(i.getQuantity())))
                .collect(Collectors.toList()));
        return restTemplate.postForObject(reservationsUrl, request, ReservationResponse.class);
    }

    /** Safe to repeat, and safe to call even if nothing was reserved. */
    public void releaseStock(String transactionId) {
        __logger.info("Releasing stock of transaction {}", transactionId);
        restTemplate.delete(reservationsUrl + "/{transactionId}", transactionId);
    }
}
