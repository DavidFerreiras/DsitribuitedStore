package sic.saga.demo.store.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import sic.saga.demo.store.config.StoreProperties;
import sic.saga.demo.store.entity.Product;
import sic.saga.demo.store.entity.Store;
import sic.saga.demo.store.exception.StoreException;
import sic.saga.demo.store.model.SaleRequest;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * Writes a local sale in the sales, sale_items and payments tables, with the same
 * rules as the data of setup-master. Always part of the transaction that changes
 * the stock, so a sale without stock leaves nothing behind.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class SaleLedger {

    private final JdbcTemplate jdbc;
    private final StoreService prices;
    private final StoreProperties properties;

    public SaleLedger(JdbcTemplate jdbc, StoreService prices, StoreProperties properties) {
        this.jdbc = jdbc;
        this.prices = prices;
        this.properties = properties;
    }

    /**
     * Sales of a store are recorded one at a time, because sale_number has no gaps.
     * NO KEY leaves room for the foreign keys of concurrent reservations.
     */
    public void lock(Store store) {
        jdbc.queryForObject("SELECT store_id FROM retail.stores WHERE store_id = ? FOR NO KEY UPDATE", Long.class, store.getId());
    }

    /** Returns the sale_id. */
    public Long record(Store store, SaleRequest sale, Map<Product, BigDecimal> lines) {
        if (sale.getCustomerId() != null && jdbc.queryForObject(
                "SELECT count(*) FROM retail.customers WHERE customer_id = ?", Integer.class, sale.getCustomerId()) == 0) {
            throw new StoreException("Unknown customer " + sale.getCustomerId());
        }
        Long saleId = jdbc.queryForObject("INSERT INTO retail.sales (store_id, customer_id, channel, sale_number, status) "
                + "SELECT ?, ?, 'STORE', COALESCE(MAX(sale_number), 0) + 1, 'PAID' FROM retail.sales WHERE store_id = ? "
                + "RETURNING sale_id", Long.class, store.getId(), sale.getCustomerId(), store.getId());

        BigDecimal rate = properties.getTaxRatePct();
        BigDecimal gross = BigDecimal.ZERO;
        BigDecimal net = BigDecimal.ZERO;
        for (Map.Entry<Product, BigDecimal> line : lines.entrySet()) {
            BigDecimal price = prices.getPrice(store, line.getKey()).getAmount();
            BigDecimal amount = line.getValue().multiply(price);
            BigDecimal total = amount.add(percentage(amount, rate)).setScale(2, RoundingMode.HALF_UP);
            jdbc.update("INSERT INTO retail.sale_items (sale_id, product_id, quantity, unit_price, tax_rate_pct, line_total) "
                    + "VALUES (?, ?, ?, ?, ?, ?)", saleId, line.getKey().getId(), line.getValue(), price, rate, total);
            gross = gross.add(amount);
            net = net.add(total);
        }
        jdbc.update("UPDATE retail.sales SET total_gross = ?, total_tax = ?, total_net = ? WHERE sale_id = ?",
                gross.setScale(2, RoundingMode.HALF_UP), percentage(gross, rate).setScale(2, RoundingMode.HALF_UP), net, saleId);
        SaleRequest.PaymentMethod method = sale.getPaymentMethod() == null ? SaleRequest.PaymentMethod.CASH : sale.getPaymentMethod();
        jdbc.update("INSERT INTO retail.payments (sale_id, method, amount, status) "
                + "VALUES (?, CAST(? AS retail.payment_method), ?, 'CAPTURED')", saleId, method.name(), net);
        return saleId;
    }

    private static BigDecimal percentage(BigDecimal value, BigDecimal rate) {
        return value.multiply(rate).movePointLeft(2);
    }
}
