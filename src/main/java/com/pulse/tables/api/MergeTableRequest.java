package com.pulse.tables.api;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record MergeTableRequest(@NotNull UUID primaryTableId) { }