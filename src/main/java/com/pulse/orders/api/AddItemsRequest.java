package com.pulse.orders.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * Artikuj të rinj mbi një porosi ekzistuese.
 *
 * Përdor të njëjtin ItemRequest si krijimi: klienti nuk ka pse të dijë
 * dy formate për të njëjtën gjë, dhe një ndryshim i strukturës preket
 * në një vend të vetëm.
 */
public record AddItemsRequest(

        @NotEmpty(message = "Duhet së paku një artikull")
        @Valid
        List<CreateOrderRequest.ItemRequest> items
) { }