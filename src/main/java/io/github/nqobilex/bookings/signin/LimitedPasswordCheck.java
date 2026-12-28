package io.github.nqobilex.bookings.signin;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.WebAuthenticationDetails;

/** The normal password check, behind SignInLimits. Too many tries looks the same as a wrong password. */
class LimitedPasswordCheck extends DaoAuthenticationProvider {

    private static final Logger log = LoggerFactory.getLogger(LimitedPasswordCheck.class);

    private final SignInLimits limits;

    LimitedPasswordCheck(Users users, SignInLimits limits) {
        super(users);
        this.limits = limits;
    }

    @Override
    public Authentication authenticate(Authentication attempt) {
        var ip = attempt.getDetails() instanceof WebAuthenticationDetails web ? web.getRemoteAddress() : "unknown";
        if (!limits.mayTry(attempt.getName(), ip)) {
            log.warn("sign-in blocked: too many tries from {}", ip);
            throw new BadCredentialsException("Too many tries");
        }
        var result = super.authenticate(attempt);
        limits.succeeded(attempt.getName(), ip);
        return result;
    }
}
