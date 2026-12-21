package de.kontower.kontower.account.application;

import java.util.function.Supplier;

/**
 * Test double for {@link TransactionRunner}: runs the work directly and records how often each
 * kind of transaction was used and whether a transaction is active right now.
 */
final class RecordingTransactionRunner implements TransactionRunner {

    int readWriteTransactions;
    int readOnlyTransactions;
    private int depth;

    boolean isActive() {
        return depth > 0;
    }

    @Override
    public <T> T inTransaction(Supplier<T> work) {
        readWriteTransactions++;
        return run(work);
    }

    @Override
    public <T> T inReadOnlyTransaction(Supplier<T> work) {
        readOnlyTransactions++;
        return run(work);
    }

    private <T> T run(Supplier<T> work) {
        depth++;
        try {
            return work.get();
        } finally {
            depth--;
        }
    }
}
