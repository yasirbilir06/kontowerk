package de.kontower.kontower.account.api;

import de.kontower.kontower.account.api.request.OpenAccountRequest;
import de.kontower.kontower.account.api.response.AccountResponse;
import de.kontower.kontower.account.application.AccountNotFoundException;
import de.kontower.kontower.account.application.ConcurrencyConflictException;
import de.kontower.kontower.account.application.GetAccountService;
import de.kontower.kontower.account.application.OpenAccountService;
import de.kontower.kontower.account.domain.Account;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST entry point of the account module. Translates HTTP to use-case calls; contains no business rules.
 */
@RestController
@RequestMapping("/accounts")
public class AccountController {

    private final OpenAccountService openAccountService;
    private final GetAccountService getAccountService;

    public AccountController(OpenAccountService openAccountService, GetAccountService getAccountService) {
        this.openAccountService = openAccountService;
        this.getAccountService = getAccountService;
    }

    @PostMapping
    public ResponseEntity<AccountResponse> openAccount(@Valid @RequestBody OpenAccountRequest request) {
        Account account = openAccountService.openAccount(request.customerId());
        return ResponseEntity.status(HttpStatus.CREATED).body(AccountResponse.from(account));
    }

    @GetMapping("/{accountId}")
    public ResponseEntity<AccountResponse> getAccount(@PathVariable UUID accountId) {
        Account account = getAccountService.getAccount(accountId);
        return ResponseEntity.ok(AccountResponse.from(account));
    }

    /** Maps the use case's "not found" outcome to a 404 problem detail; scoped to this controller. */
    @ExceptionHandler(AccountNotFoundException.class)
    ProblemDetail handleAccountNotFound(AccountNotFoundException exception) {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND, "Account " + exception.accountId() + " was not found");
    }

    /** Maps a conflict with a concurrent request to a 409 problem detail; nothing was stored. */
    @ExceptionHandler(ConcurrencyConflictException.class)
    ProblemDetail handleConcurrencyConflict() {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, "The account was changed by another request. Please retry.");
    }
}
