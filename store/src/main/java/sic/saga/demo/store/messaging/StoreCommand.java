package sic.saga.demo.store.messaging;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Request from the stock service to one store, or to all of them. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StoreCommand {

    public enum Type { QUERY, RESERVE, RELEASE }

    private Type type;
    /** Products to report in a QUERY. Empty means all. */
    private List<String> skus;
    private UUID transactionId;
    private String sku;
    private BigDecimal quantity;
}
