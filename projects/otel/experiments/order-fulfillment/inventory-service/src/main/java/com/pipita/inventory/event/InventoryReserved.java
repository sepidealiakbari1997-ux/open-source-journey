package com.pipita.inventory.event;

import java.util.UUID;

public record InventoryReserved(UUID orderId, String sku, Long quantity) {

}
