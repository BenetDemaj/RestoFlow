package com.pulse.inventory.domain;

import java.io.Serializable;
import java.util.UUID;

public record StockLevelId(UUID locationId, UUID ingredientId) implements Serializable {
    public StockLevelId() { this(null, null); }   // e kërkon JPA
}