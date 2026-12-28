package io.github.nqobilex.bookings.business;

import org.springframework.jdbc.datasource.ConnectionHolder;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Tells PostgreSQL which business each transaction is for, so that row level security can hide
 * every other business's rows. The setting ends with the transaction. Work done with no business
 * set, or outside a transaction, sees no business rows at all.
 */
@Component
class BusinessTransactionManager extends JdbcTransactionManager {

    BusinessTransactionManager(DataSource dataSource) {
        super(dataSource);
    }

    @Override
    protected void doBegin(Object transaction, TransactionDefinition definition) {
        super.doBegin(transaction, definition);
        var current = CurrentBusiness.find();
        var holder = (ConnectionHolder) TransactionSynchronizationManager.getResource(obtainDataSource());
        try (var set = holder.getConnection().prepareStatement(
                "SELECT set_config('app.business_id', ?, true), set_config('app.user_id', ?, true)")) {
            set.setString(1, text(current.map(Membership::businessId).orElse(null)));
            set.setString(2, text(current.map(Membership::userId).orElse(null)));
            set.execute();
        } catch (SQLException e) {
            doCleanupAfterCompletion(transaction);
            throw new CannotCreateTransactionException("Could not set the business", e);
        }
    }

    private static String text(UUID id) {
        return id == null ? "" : id.toString();
    }
}
