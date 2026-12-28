package io.github.nqobilex.bookings.demo;

import io.github.nqobilex.bookings.business.CurrentBusiness;
import io.github.nqobilex.bookings.business.Membership;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

/** Two made-up businesses for local work. Runs only in the dev profile and only against this computer. */
@Component
@Profile("dev")
@Order(1)
class DemoData implements ApplicationRunner {

    private static final ZoneId ZONE = ZoneId.of("Africa/Johannesburg");

    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;
    private final PasswordEncoder encoder;
    private final Clock clock;
    private final String databaseUrl;

    DemoData(JdbcClient jdbc, TransactionTemplate transaction, PasswordEncoder encoder, Clock clock,
             @Value("${spring.datasource.url}") String databaseUrl) {
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.encoder = encoder;
        this.clock = clock;
        this.databaseUrl = databaseUrl;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!databaseUrl.startsWith("jdbc:postgresql://localhost:")) {
            throw new IllegalStateException("The dev profile only works with a database on this computer");
        }
        add("demo-pool-crew", "Demo Pool Crew", "owner@pool.example", "Pool clean", "1 Example Street", "North");
        add("demo-tutor", "Demo Tutor", "owner@tutor.example", "Maths lesson", "2 Example Street", "South");
    }

    private void add(String slug, String name, String email, String service, String address, String area) {
        if (jdbc.sql("SELECT count(*) FROM business WHERE slug = ?").param(slug).query(Integer.class).single() > 0) {
            return;
        }
        var user = UUID.randomUUID();
        var business = UUID.randomUUID();
        CurrentBusiness.call(new Membership(user, business, name, ZONE, Membership.Role.OWNER), () -> {
            transaction.executeWithoutResult(status -> {
                jdbc.sql("INSERT INTO app_user (id, email, password_hash) VALUES (?, ?, ?)")
                        .params(user, email, encoder.encode("local-demo-only")).update();
                jdbc.sql("INSERT INTO business (id, slug, name) VALUES (?, ?, ?)").params(business, slug, name).update();
                jdbc.sql("INSERT INTO membership (business_id, user_id, role) VALUES (?, ?, 'owner')")
                        .params(business, user).update();
                var offering = jdbc.sql("""
                        INSERT INTO offering (business_id, kind, name, duration)
                        VALUES (?, 'appointment', ?, '1 hour') RETURNING id""")
                        .params(business, service).query(UUID.class).single();
                var place = jdbc.sql("INSERT INTO place (business_id, address) VALUES (?, ?) RETURNING id")
                        .params(business, address).query(UUID.class).single();
                jdbc.sql("INSERT INTO area (business_id, name, weekdays) VALUES (?, ?, '{1,3,5}')")
                        .params(business, area).update();
                for (int hour : new int[]{9, 11, 14}) {
                    var start = LocalDate.now(clock.withZone(ZONE)).atTime(LocalTime.of(hour, 0)).atZone(ZONE)
                            .toOffsetDateTime();
                    jdbc.sql("""
                            INSERT INTO session (business_id, offering_id, place_id, during, capacity)
                            VALUES (?, ?, ?, tstzrange(?, ?), 1)""")
                            .params(business, offering, place, start, start.plusHours(1)).update();
                }
            });
            return null;
        });
    }
}
