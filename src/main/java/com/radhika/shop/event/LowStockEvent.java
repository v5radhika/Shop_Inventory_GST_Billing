package com.radhika.shop.event;

public record LowStockEvent(Long productId, String sku, String name, int stockQty, int reorderLevel) {
}
