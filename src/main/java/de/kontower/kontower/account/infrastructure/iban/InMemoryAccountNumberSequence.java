    package de.kontower.kontower.account.infrastructure.iban;

    import java.util.concurrent.atomic.AtomicLong;

    /**
     * Thread-safe in-memory {@link AccountNumberSequence} based on {@link AtomicLong}.
     * <p>
     * Uniqueness holds only within a single JVM and only until the application restarts: the
     * sequence starts again from its first value on every start, and separate application
     * instances do not share it. A durable, shared database sequence must replace it before
     * accounts are persisted.
     */
    public class InMemoryAccountNumberSequence implements AccountNumberSequence {

        public static final long DEFAULT_FIRST_VALUE = 1;

        private final AtomicLong next;

        public InMemoryAccountNumberSequence() {
            this(DEFAULT_FIRST_VALUE);
        }

        public InMemoryAccountNumberSequence(long firstValue) {
            if (firstValue < 1) {
                throw new IllegalArgumentException("firstValue must be at least 1 but was " + firstValue);
            }
            this.next = new AtomicLong(firstValue);
        }

        @Override
        public long nextValue() {
            return next.getAndIncrement();
        }
    }
