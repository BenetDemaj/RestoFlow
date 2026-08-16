package com.pulse.shared.tenant;

import org.springframework.jdbc.datasource.DelegatingDataSource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

/**
 * Vendos `app.tenant_id` në çdo lidhje para se aplikacioni ta përdorë.
 *
 * Pse në nivel lidhjeje dhe jo brenda transaksionit me SET LOCAL:
 * HikariCP e jep lidhjen ekskluzivisht derisa të mbyllet, prandaj
 * vendosja në momentin e marrjes mbulon gjithçka që ndodh me të —
 * përfshirë leximet jashtë transaksioneve.
 *
 * KRITIKE: vlera vendoset GJITHMONË, edhe kur konteksti mungon.
 * Nëse do ta linim ashtu siç ishte, një lidhje e kthyer në pool do të
 * mbante tenantin e kërkesës së mëparshme — dhe kërkesa e radhës do
 * të lexonte të dhënat e tij. Kjo do të ishte pikërisht vrima që RLS
 * synon të mbyllë.
 *
 * Vendosja me set_config të parametrizuar, jo me tekst të bashkuar:
 * ndryshe një UUID i falsifikuar mund të mbyllte thonjëzat.
 */
public class TenantAwareDataSource extends DelegatingDataSource {

    public TenantAwareDataSource(DataSource target) {
        super(target);
    }

    @Override
    public Connection getConnection() throws SQLException {
        return prepare(super.getConnection());
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return prepare(super.getConnection(username, password));
    }

    private Connection prepare(Connection connection) throws SQLException {
        UUID tenantId = TenantContext.get();

        try (var statement = connection.prepareStatement(
                "SELECT set_config('app.tenant_id', ?, false)")) {
            statement.setString(1, tenantId == null ? "" : tenantId.toString());
            statement.execute();
        } catch (SQLException e) {
            connection.close();
            throw e;
        }

        return connection;
    }
}