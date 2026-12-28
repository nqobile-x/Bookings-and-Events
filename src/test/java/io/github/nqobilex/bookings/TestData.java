package io.github.nqobilex.bookings;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Sets up made-up businesses as the database superuser, so the app's own rules stay out of the way. */
@Component
public class TestData {

    public static final String PASSWORD = "correct horse battery";

    public final JdbcClient superuser;
    private final String hash;

    TestData(PasswordEncoder encoder) {
        this.superuser = JdbcClient.create(new DriverManagerDataSource(TestSetup.databaseUrl(),
                TestSetup.POSTGRES.getUsername(), TestSetup.POSTGRES.getPassword()));
        this.hash = encoder.encode(PASSWORD);
    }

    public Person owner() {
        var business = superuser.sql("INSERT INTO business (slug, name) VALUES (?, 'Test business') RETURNING id")
                .param("t-" + UUID.randomUUID().toString().substring(0, 8)).query(UUID.class).single();
        return person(business, "owner", null);
    }

    public Person workerFor(Person owner) {
        var diary = superuser.sql("INSERT INTO resource (business_id, kind, name) VALUES (?, 'worker', 'W') RETURNING id")
                .param(owner.business()).query(UUID.class).single();
        return person(owner.business(), "worker", diary);
    }

    public UUID areaFor(Person owner, String name) {
        return superuser.sql("INSERT INTO area (business_id, name) VALUES (?, ?) RETURNING id")
                .params(owner.business(), name).query(UUID.class).single();
    }

    private Person person(UUID business, String role, UUID diary) {
        var email = "p-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        var user = superuser.sql("INSERT INTO app_user (email, password_hash) VALUES (?, ?) RETURNING id")
                .params(email, hash).query(UUID.class).single();
        superuser.sql("INSERT INTO membership (business_id, user_id, role, resource_id) VALUES (?, ?, ?, ?)")
                .params(business, user, role, diary).update();
        return new Person(user, email, business);
    }

    public record Person(UUID id, String email, UUID business) {
    }
}
