package de.kontower.kontower.account.api.request;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * HTTP request body for {@code POST /accounts}.
 *
 * @param customerId id of the customer who will own the new account
 */
public record OpenAccountRequest(@NotNull UUID customerId) {
}
