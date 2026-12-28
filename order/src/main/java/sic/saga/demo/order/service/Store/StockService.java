package sic.saga.demo.order.service.Store;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import sic.saga.demo.order.model.OrderMessage;
import sic.saga.demo.order.service.Store.DTO.InventoryDTO;
import sic.saga.demo.order.service.Store.DTO.InventoryMovement;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

@Service
public class StockService {

    private final String storeCode = "ST-002";
    private final RestTemplate restTemplate;
    private final String storeBaseUrl;
    private Logger __logger = LoggerFactory.getLogger(getClass());

    public StockService(RestTemplate restTemplate,
                        @Value("${services.store.url}") String storeBaseUrl) {
        this.restTemplate = restTemplate;
        this.storeBaseUrl = storeBaseUrl;
    }

    private Boolean validateStock(OrderMessage movements) throws JsonProcessingException {
        ResponseEntity<String> entity =  restTemplate.getForEntity(
                storeBaseUrl + "/store-service/inventory?code="+storeCode,
                String.class
        );
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        List<InventoryDTO> inventory = mapper.readValue(
                entity.getBody(),
                mapper.getTypeFactory().constructCollectionType(List.class, InventoryDTO.class)
        );
        return movements.getItemLists().stream().noneMatch(item ->
                inventory.parallelStream().
                        noneMatch(inv -> Objects.equals(item.getSku(), inv.getProductSku())
                                && BigDecimal.valueOf(item.getQuantity()).equals(inv.getQtyOnHand().subtract(inv.getSafetyStock()))));
    }

    //Assumes the local store code, could be improved by having a way to verify what stores have the products
    public void reserveStock(OrderMessage movements) throws JsonProcessingException {
        if(!validateStock(movements)){
            throw new IllegalArgumentException("Not enough stock for this operation");
        }
        List<InventoryMovement> release = (List<InventoryMovement>) movements.getItemLists().parallelStream()
                .map(m -> new InventoryMovement(m.getSku(), storeCode, BigDecimal.valueOf(m.getQuantity())));

        __logger.info("Reserving stock: {}", movements);
        restTemplate.postForEntity(
                storeBaseUrl + "/store-service/inventory",
                release,
                String.class
        );
    }

    //Assumes the local store code, could be improved by having a way to verify what stores have the products
    public void releaseStock(OrderMessage movements) {
        List<InventoryMovement> release = (List<InventoryMovement>) movements.getItemLists().parallelStream()
                .map(m -> new InventoryMovement(m.getSku(), storeCode, BigDecimal.valueOf(m.getQuantity()).negate()));

        __logger.info("Releasing stock: {}", release);
        restTemplate.postForEntity(
                storeBaseUrl + "/store-service/inventory",
                release,
                String.class
        );
    }
}