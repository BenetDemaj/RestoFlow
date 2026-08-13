package com.pulse.tenants.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Adresa si value object — nuk ka identitet të vetin, jeton brenda
 * lokacionit dhe ruhet në të njëjtat kolona të tabelës locations.
 *
 * Record sepse është e pandryshueshme: për ta ndryshuar krijon një
 * të re, nuk modifikon këtë. Hibernate 6.2+ i mbështet records si
 * embeddables pa asnjë konfigurim shtesë.
 */
@Embeddable
public record Address(

        @Column(name = "address_line1", length = 200)
        String line1,

        @Column(length = 100)
        String city,

        @Column(length = 100)
        String county,

        @Column(name = "state_code", length = 10)
        String stateCode,

        @Column(name = "postal_code", length = 20)
        String postalCode
) { }