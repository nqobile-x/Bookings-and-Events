package io.github.nqobilex.bookings.business;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Repository
class Memberships {

    private final JdbcClient jdbc;

    Memberships(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** One person, one business for now. A person with several gets the first by name. */
    @Transactional(readOnly = true)
    public Optional<Membership> findFor(UUID userId) {
        return jdbc.sql("""
                        SELECT b.id, b.name, b.time_zone, m.role
                          FROM membership m JOIN business b ON b.id = m.business_id
                         WHERE m.user_id = ? ORDER BY b.name, b.id LIMIT 1""")
                .param(userId)
                .query((row, n) -> new Membership(userId, row.getObject("id", UUID.class), row.getString("name"),
                        ZoneId.of(row.getString("time_zone")),
                        Membership.Role.valueOf(row.getString("role").toUpperCase(Locale.ROOT))))
                .optional();
    }
}
