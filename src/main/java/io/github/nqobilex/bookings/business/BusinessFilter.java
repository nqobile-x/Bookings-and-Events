package io.github.nqobilex.bookings.business;

import io.github.nqobilex.bookings.signin.SignedInUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Looks up the signed-in person's business on every request, so removing someone from a business
 * takes effect at once. Runs inside the security chain, just before the access rules.
 */
public class BusinessFilter extends OncePerRequestFilter {

    private final Memberships memberships;

    BusinessFilter(Memberships memberships) {
        this.memberships = memberships;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof SignedInUser user)) {
            chain.doFilter(request, response);
            return;
        }
        var alone = Membership.userOnly(user.id());
        var membership = CurrentBusiness.call(alone, () -> memberships.findFor(user.id())).orElse(alone);
        try {
            CurrentBusiness.call(membership, () -> {
                chain.doFilter(request, response);
                return null;
            });
        } catch (IOException | ServletException | RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new ServletException(e);
        }
    }

    public static <T> AuthorizationManager<T> member() {
        return (authentication, target) -> new AuthorizationDecision(CurrentBusiness.isSet());
    }

    public static <T> AuthorizationManager<T> owner() {
        return (authentication, target) -> new AuthorizationDecision(CurrentBusiness.isOwner());
    }
}
