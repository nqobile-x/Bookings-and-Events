package io.github.nqobilex.bookings;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;

/**
 * A real PostgreSQL in Docker with the same two logins as everywhere else. Tests run as booking_app
 * on purpose: a test that ran as a superuser would never notice a missing security rule.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestSetup {

    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:18-alpine"))
                    .withCopyFileToContainer(MountableFile.forHostPath("database/roles.sql"),
                            "/docker-entrypoint-initdb.d/roles.sql");

    static String databaseUrl() {
        return "jdbc:postgresql://" + POSTGRES.getHost() + ":" + POSTGRES.getMappedPort(5432) + "/bookings";
    }

    /** Starts the database once for all tests, before the app reads its settings. */
    static class Database implements ApplicationContextInitializer<ConfigurableApplicationContext> {

        @Override
        public void initialize(ConfigurableApplicationContext context) {
            POSTGRES.start();
            TestPropertyValues.of("DB_URL=" + databaseUrl(), "DB_OWNER_USER=booking_owner",
                    "DB_OWNER_PASSWORD=local-only", "DB_APP_PASSWORD=local-only").applyTo(context);
        }
    }

    @Bean
    @Primary
    Mailbox mailbox() {
        return new Mailbox();
    }

    /** Keeps emails instead of sending them. */
    public static class Mailbox extends JavaMailSenderImpl {

        private final List<SimpleMailMessage> sent = new CopyOnWriteArrayList<>();

        @Override
        public void send(SimpleMailMessage message) {
            sent.add(message);
        }

        public List<String> codesFor(String email) {
            return sent.stream().filter(m -> List.of(m.getTo()).contains(email)).map(m -> {
                var code = Pattern.compile("\\b[0-9]{8}\\b").matcher(m.getText());
                return code.find() ? code.group() : "";
            }).toList();
        }

        public String newestCodeFor(String email) {
            return codesFor(email).getLast();
        }
    }
}
