package de.kontower.kontower.account.application;

import de.kontower.kontower.account.domain.Account;
import java.util.Objects;
import java.util.UUID;

/**
 * Use case: look up an existing account by its id, in a read-only transaction of the
 * {@link TransactionRunner}.
 */
public class GetAccountService {

    private final AccountRepository accountRepository;
    private final TransactionRunner transactionRunner;

    public GetAccountService(AccountRepository accountRepository, TransactionRunner transactionRunner) {
        this.accountRepository = Objects.requireNonNull(accountRepository, "accountRepository must not be null");
        this.transactionRunner = Objects.requireNonNull(transactionRunner, "transactionRunner must not be null");
    }

    /**
     * @throws NullPointerException     if {@code accountId} is null
     * @throws AccountNotFoundException if no account with this id exists
     */
    public Account getAccount(UUID accountId) {
        Objects.requireNonNull(accountId, "accountId must not be null");
        return transactionRunner.inReadOnlyTransaction(() -> accountRepository.findById(accountId))
                .orElseThrow(() -> new AccountNotFoundException(accountId));
    }
}
