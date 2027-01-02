package sic.saga.demo.stock.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Data
@Component
@ConfigurationProperties("app.stock")
public class StockProperties {
    /** How long to wait for the stores to report their stock. */
    private long queryTimeoutMs = 1500;
    /** How long to wait for a store to answer a reserve or release. */
    private long commandTimeoutMs = 2000;
    /** ReserveStock gives up after this time. Must be lower than the order service's read timeout. */
    private long reserveDeadlineMs = 10000;
    /** Online orders use the stock of the stores when headquarters has none. */
    private boolean storeFallback = true;
    /** VAT added to the prices of the online catalogue. */
    private BigDecimal taxRatePct = new BigDecimal("23");
}
