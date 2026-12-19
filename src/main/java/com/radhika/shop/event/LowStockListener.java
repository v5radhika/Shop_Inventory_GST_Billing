package com.radhika.shop.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Runs only after the sale transaction commits, so a rolled-back sale never triggers an alert.
 * Replace the log line with an email, SMS or WhatsApp notification.
 */
@Component
public class LowStockListener {

    private static final Logger log = LoggerFactory.getLogger(LowStockListener.class);

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onLowStock(LowStockEvent event) {
        log.warn("LOW STOCK: {} ({}) has {} left, reorder level is {}",
            event.name(), event.sku(), event.stockQty(), event.reorderLevel());
    }
}
