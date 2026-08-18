package com.pulse.orders.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Anulimi i një artikulli kërkon gjithmonë arsye.
 *
 * Ashtu si zbritjet, anulimi i artikujve është pikë e njohur abuzimi:
 * kamarieri e anulon artikullin pas përgatitjes, klienti paguan me
 * para në dorë, dhe fatura nuk e tregon kurrë. Arsyeja e detyrueshme
 * plus emri i autorit e bëjnë sjelljen të dukshme në raport.
 */
public record VoidItemRequest(
        @NotBlank(message = "Arsyeja është e detyrueshme")
        @Size(max = 500)
        String reason
) { }