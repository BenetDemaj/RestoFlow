package com.pulse.shared.tenant;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import javax.sql.DataSource;

@Configuration
public class TenantDataSourceConfig {

    @Value("${spring.datasource.url}")
    private String url;

    @Value("${spring.datasource.username}")
    private String username;

    @Value("${spring.datasource.password}")
    private String password;

    /**
     * DataSource-i i vërtetë, i mbështjellë nga ai që vendos tenantin.
     *
     * Flyway e merr këtë bean, dhe kjo është e qëllimshme: migrimet
     * janë DDL, të cilat RLS nuk i prek — por nëse ndonjë migrim i
     * ardhshëm fut të dhëna me tenant_id, konteksti do të mungojë dhe
     * do të dështojë me zë, në vend që të kalojë në heshtje.
     */
    @Bean
    @Primary
    public DataSource dataSource() {
        HikariDataSource hikari = new HikariDataSource();
        hikari.setJdbcUrl(url);
        hikari.setUsername(username);
        hikari.setPassword(password);
        hikari.setPoolName("PulsePool");

        return new TenantAwareDataSource(hikari);
    }
}