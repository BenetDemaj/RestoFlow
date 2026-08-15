package com.pulse.suppliers.service;

import com.pulse.suppliers.domain.SupplierProductMapping;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Përputh tekstin e faturës me përbërësit e njohur.
 *
 * Strategjia është e thjeshtë me qëllim: normalizim dhe krahasim i
 * saktë, pastaj përfshirje. Algoritmet e ngjashmërisë (Levenshtein,
 * trigram) sjellin përputhje të gabuara që duken të sakta — dhe një
 * përputhje e gabuar në inventar është më e keqe se asnjë përputhje,
 * sepse askush s'e kontrollon atë që duket në rregull.
 *
 * Saktësia e vërtetë vjen nga tabela e përputhjeve që rritet me çdo
 * konfirmim njerëzor, jo nga zgjuarsia e këtij algoritmi.
 */
@Component
public class InvoiceMatcher {

    /**
     * Normalizon tekstin: shkronja të vogla, pa shenja pikësimi,
     * hapësira të njësuara. "MOZZ. F.LATTE  2,5KG" → "mozz f latte 2 5kg"
     */
    public static String normalize(String text) {
        if (text == null) return "";
        return text.toLowerCase(Locale.ROOT)
                .replaceAll("[.,;:/\\\\_-]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    /**
     * Kthen përputhjen nëse ekziston. Asnjë hamendësim: ose teksti
     * përputhet saktësisht pas normalizimit, ose njëri përmban tjetrin
     * në mënyrë të qartë.
     */
    public Optional<SupplierProductMapping> match(String lineText,
                                                  List<SupplierProductMapping> known) {
        String needle = normalize(lineText);
        if (needle.isEmpty()) {
            return Optional.empty();
        }

        // 1. Përputhje e saktë — rasti më i besueshëm.
        for (SupplierProductMapping m : known) {
            if (normalize(m.getSupplierText()).equals(needle)) {
                return Optional.of(m);
            }
        }

        // 2. Përfshirje: teksti i njohur gjendet brenda rreshtit të faturës.
        //    Kërkohet së paku 6 karaktere, që "kg" apo "x4" të mos përputhen.
        SupplierProductMapping best = null;
        int bestLength = 0;

        for (SupplierProductMapping m : known) {
            String candidate = normalize(m.getSupplierText());
            if (candidate.length() < 6) {
                continue;
            }
            if (needle.contains(candidate) && candidate.length() > bestLength) {
                best = m;
                bestLength = candidate.length();
            }
        }

        return Optional.ofNullable(best);
    }
}