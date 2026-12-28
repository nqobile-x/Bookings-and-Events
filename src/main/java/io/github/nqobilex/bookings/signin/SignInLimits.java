package io.github.nqobilex.bookings.signin;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Slows down password guessing. The limits need the same internet address, so a stranger can't lock
 * an owner out of their own account from somewhere else.
 */
@Component
class SignInLimits {

    static final int PER_EMAIL_AND_IP = 10;
    static final int PER_IP = 50;

    private final JdbcClient jdbc;

    SignInLimits(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Records a try before the password is checked, so a burst of tries at once can't slip past. */
    boolean mayTry(String email, String ip) {
        jdbc.sql("DELETE FROM sign_in_attempt WHERE at < now() - interval '1 day'").update();
        jdbc.sql("INSERT INTO sign_in_attempt (email_hash, ip) VALUES (?, ?)").params(hash(email), ip).update();
        return jdbc.sql("""
                        SELECT count(*) <= ? AND count(*) FILTER (WHERE email_hash = ?) <= ?
                          FROM sign_in_attempt WHERE ip = ? AND at > now() - interval '15 minutes'""")
                .params(PER_IP, hash(email), PER_EMAIL_AND_IP, ip)
                .query(Boolean.class).single();
    }

    void succeeded(String email, String ip) {
        jdbc.sql("DELETE FROM sign_in_attempt WHERE email_hash = ? AND ip = ?").params(hash(email), ip).update();
    }

    private static byte[] hash(String email) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(Users.normal(email).getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
