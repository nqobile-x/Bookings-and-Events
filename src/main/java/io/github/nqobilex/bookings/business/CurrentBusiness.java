package io.github.nqobilex.bookings.business;

import java.util.Optional;

/**
 * The business this piece of work is for. It can only be set around a block of code, so it can't
 * leak into the next request. Every database transaction reads it: see BusinessTransactionManager.
 */
public final class CurrentBusiness {

    private static final ScopedValue<Membership> CURRENT = ScopedValue.newInstance();

    private CurrentBusiness() {
    }

    public static <T, X extends Throwable> T call(Membership membership, ScopedValue.CallableOp<T, X> work) throws X {
        return ScopedValue.where(CURRENT, membership).call(work);
    }

    static Optional<Membership> find() {
        return CURRENT.isBound() ? Optional.of(CURRENT.get()) : Optional.empty();
    }

    public static boolean isSet() {
        return find().map(m -> m.businessId() != null).orElse(false);
    }

    /** The signed-in person's business. Fails if there is none, so nothing runs for "everyone". */
    public static Membership get() {
        return find().filter(m -> m.businessId() != null)
                .orElseThrow(() -> new IllegalStateException("No business is set for this work"));
    }

    static boolean isOwner() {
        return isSet() && get().isOwner();
    }
}
