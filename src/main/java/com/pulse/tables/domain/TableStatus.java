package com.pulse.tables.domain;

public enum TableStatus {
    /** E lirë, gati për klientë. */
    FREE,
    /** Ka klientë ulur. */
    OCCUPIED,
    /** E rezervuar për një orë të caktuar. */
    RESERVED,
    /** Klientët ikën, por s'është pastruar ende. */
    DIRTY
}