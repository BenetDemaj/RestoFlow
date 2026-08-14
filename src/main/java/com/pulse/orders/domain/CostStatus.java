package com.pulse.orders.domain;

public enum CostStatus {

    /** Porosia s'është dërguar ende — kostoja nuk është ngrirë. */
    PENDING,

    /** Kostoja u llogarit nga receta ose nga lidhja direkte me stokun. */
    COSTED,

    /**
     * Produkti s'ka as recetë as lidhje me stok. Kostoja është e
     * PANJOHUR, jo zero — dhe raportet duhet ta tregojnë ashtu,
     * përndryshe një produkt i pakonfiguruar duket si marzh 100%.
     */
    NO_RECIPE
}