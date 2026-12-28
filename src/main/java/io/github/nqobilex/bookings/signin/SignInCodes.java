package io.github.nqobilex.bookings.signin;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.authentication.ott.DefaultOneTimeToken;
import org.springframework.security.authentication.ott.GenerateOneTimeTokenRequest;
import org.springframework.security.authentication.ott.OneTimeToken;
import org.springframework.security.authentication.ott.OneTimeTokenAuthenticationToken;
import org.springframework.security.authentication.ott.OneTimeTokenService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * The second factor: an 8 digit code sent by email. A code works once, for 10 minutes, for 5 tries,
 * and only in the browser session that already gave the right password for the same person.
 */
@Component
class SignInCodes implements OneTimeTokenService {

    static final Duration LIFETIME = Duration.ofMinutes(10);
    static final int TRIES = 5;
    static final int CODES_PER_HOUR = 5;

    private final JdbcClient jdbc;
    private final PasswordEncoder encoder;
    private final JavaMailSender mail;
    private final Clock clock;
    private final String appName;
    private final String from;
    private final SecureRandom random = new SecureRandom();

    SignInCodes(JdbcClient jdbc, PasswordEncoder encoder, JavaMailSender mail, Clock clock,
                @Value("${app.name}") String appName, @Value("${app.mail-from}") String from) {
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.mail = mail;
        this.clock = clock;
        this.appName = appName;
        this.from = from;
    }

    /** Makes a code and emails it. Older codes stop working. */
    @Override
    public OneTimeToken generate(GenerateOneTimeTokenRequest request) {
        var user = userWithPassword();
        var now = clock.instant();
        var expires = now.plus(LIFETIME);
        jdbc.sql("DELETE FROM sign_in_code WHERE created_at < ?").param(utc(now.minus(Duration.ofDays(1)))).update();
        int recent = jdbc.sql("SELECT count(*) FROM sign_in_code WHERE user_id = ? AND created_at > ?")
                .params(user.id(), utc(now.minus(Duration.ofHours(1)))).query(Integer.class).single();
        if (recent < CODES_PER_HOUR) {
            var code = "%08d".formatted(random.nextInt(100_000_000));
            jdbc.sql("INSERT INTO sign_in_code (user_id, code_hash, created_at, expires_at) VALUES (?, ?, ?, ?)")
                    .params(user.id(), encoder.encode(code), utc(now), utc(expires)).update();
            send(user.email(), code);
        }
        return new DefaultOneTimeToken("sent", user.getUsername(), expires);
    }

    @Override
    public OneTimeToken consume(OneTimeTokenAuthenticationToken attempt) {
        var user = userWithPassword();
        var now = clock.instant();
        // Counting the try and reading the code is one step, so tries at the same moment all count.
        var found = jdbc.sql("""
                        UPDATE sign_in_code SET attempts = attempts + 1
                         WHERE id = (SELECT id FROM sign_in_code WHERE user_id = ? ORDER BY created_at DESC LIMIT 1)
                           AND used_at IS NULL AND expires_at > ? AND attempts < ?
                        RETURNING id, code_hash""")
                .params(user.id(), utc(now), TRIES)
                .query((row, n) -> new StoredCode(row.getObject("id", UUID.class), row.getString("code_hash")))
                .optional();
        if (found.isEmpty() || !encoder.matches(attempt.getTokenValue().strip(), found.get().hash())) {
            return null;
        }
        int used = jdbc.sql("UPDATE sign_in_code SET used_at = ? WHERE id = ? AND used_at IS NULL")
                .params(utc(now), found.get().id()).update();
        return used == 1 ? new DefaultOneTimeToken("used", user.getUsername(), now) : null;
    }

    private void send(String email, String code) {
        var message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject("Your " + appName + " sign-in code");
        message.setText("""
                Your sign-in code is %s

                It works once and expires in %d minutes. Never give it to anyone, including us.
                If you didn't just sign in, someone knows your password, so change it.
                """.formatted(code, LIFETIME.toMinutes()));
        mail.send(message);
    }

    static boolean gavePassword(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof SignedInUser
                && authentication.getAuthorities().stream()
                .anyMatch(a -> FactorGrantedAuthority.PASSWORD_AUTHORITY.equals(a.getAuthority()));
    }

    private static SignedInUser userWithPassword() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!gavePassword(authentication)) {
            throw new org.springframework.security.authentication.ott.InvalidOneTimeTokenException("Password first");
        }
        return (SignedInUser) authentication.getPrincipal();
    }

    private static Object utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private record StoredCode(UUID id, String hash) {
    }
}
