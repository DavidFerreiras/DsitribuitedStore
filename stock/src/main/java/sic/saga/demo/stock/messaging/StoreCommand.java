package sic.saga.demo.stock.messaging;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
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

    public static StoreCommand query(Collection<String> skus) {
        return new StoreCommand(Type.QUERY, new ArrayList<>(skus), null, null, null);
    }

    public static StoreCommand reserve(UUID transactionId, String sku, BigDecimal quantity) {
        return new StoreCommand(Type.RESERVE, null, transactionId, sku, quantity);
    }

    public static StoreCommand release(UUID transactionId, String sku) {
        return new StoreCommand(Type.RELEASE, null, transactionId, sku, null);
    }
}
