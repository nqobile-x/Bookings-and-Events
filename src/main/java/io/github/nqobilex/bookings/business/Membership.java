package io.github.nqobilex.bookings.business;

import java.time.ZoneId;
import java.util.UUID;

/** Who is signed in, and for which business. A null businessId means no business is chosen yet. */
public record Membership(UUID userId, UUID businessId, String businessName, ZoneId timeZone, Role role) {

    public enum Role { OWNER, WORKER }

    public boolean isOwner() {
        return role == Role.OWNER;
    }

    /** For work done before a business is known, such as finding out which ones a person belongs to. */
    static Membership userOnly(UUID userId) {
        return new Membership(userId, null, null, null, null);
    }
}
