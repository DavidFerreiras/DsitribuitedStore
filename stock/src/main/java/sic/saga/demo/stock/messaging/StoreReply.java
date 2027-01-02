package sic.saga.demo.stock.messaging;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** Answer of a store to a {@link StoreCommand}. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StoreReply {
    private String storeCode;
    private boolean accepted;
    private List<StockLevel> stock;
}
