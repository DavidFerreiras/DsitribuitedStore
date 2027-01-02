package sic.saga.demo.store.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties("app.store")
public class StoreProperties {
    /** The location that owns this database. */
    private String code;
    private LocationType locationType = LocationType.STORE;

    public enum LocationType { HQ, STORE }
}
