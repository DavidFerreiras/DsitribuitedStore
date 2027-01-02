package sic.saga.demo.store.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Data
@Component
@ConfigurationProperties("app.store")
public class StoreProperties {
    /** The location that owns this database. */
    private String code;
    private LocationType locationType = LocationType.STORE;
    /** VAT added to local sales. */
    private BigDecimal taxRatePct = new BigDecimal("23");

    public enum LocationType { HQ, STORE }
}
