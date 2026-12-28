package io.github.nqobilex.bookings.signin;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Repository;

import java.util.Locale;
import java.util.UUID;

@Repository
class Users implements UserDetailsService {

    private final JdbcClient jdbc;

    Users(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public SignedInUser loadUserByUsername(String email) {
        return jdbc.sql("SELECT id, email, password_hash FROM app_user WHERE email = ?")
                .param(normal(email))
                .query((row, n) -> new SignedInUser(row.getObject("id", UUID.class), row.getString("email"),
                        row.getString("password_hash")))
                .optional()
                .orElseThrow(() -> new UsernameNotFoundException("No such user"));
    }

    static String normal(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
