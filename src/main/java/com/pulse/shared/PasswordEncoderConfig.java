package com.pulse.shared;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class PasswordEncoderConfig {

    /**
     * Strength 10 (~60ms për hash), jo 12 (~250ms).
     *
     * Arsyeja është specifike për POS: BCrypt është CPU-bound, pra
     * virtual threads nuk ndihmojnë fare. Në fillim të ndërrimit hyjnë
     * 20 punonjës brenda pak minutash — me 250ms secili, bërthamat
     * mbyten pikërisht kur restoranti po hapet.
     *
     * Mbrojtja reale kundër forcës brutale nuk është kostoja e hash-it,
     * por kufizimi i përpjekjeve: failed_attempts dhe locked_until te
     * entiteti User.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }
}