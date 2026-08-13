package com.pulse.orders.repository;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Ekziston vetëm që OrderCounterRepository të ketë një tip entiteti.
 * Nuk përdoret kurrë direkt — numërimi bëhet me query native.
 */
@Entity
@Table(name = "order_counters")
public class OrderCounterStub {

    @Id
    @Column(name = "location_id")
    private UUID locationId;

    @Column(name = "business_date")
    private LocalDate businessDate;

    @Column(name = "last_number")
    private long lastNumber;

    protected OrderCounterStub() {
    }
}