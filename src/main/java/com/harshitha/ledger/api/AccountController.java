package com.harshitha.ledger.api;

import com.harshitha.ledger.api.Dtos.AccountResponse;
import com.harshitha.ledger.api.Dtos.CreateAccountRequest;
import com.harshitha.ledger.api.Dtos.EntryResponse;
import com.harshitha.ledger.service.AccountService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final AccountService accounts;

    public AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse open(@Valid @RequestBody CreateAccountRequest request) {
        return AccountResponse.from(accounts.open(request.id(), request.name(), request.currency(),
                request.openingBalanceMinor()));
    }

    @GetMapping("/{id}")
    public AccountResponse get(@PathVariable String id) {
        return AccountResponse.from(accounts.get(id));
    }

    @GetMapping("/{id}/entries")
    public List<EntryResponse> entries(@PathVariable String id) {
        return accounts.entries(id).stream().map(EntryResponse::from).toList();
    }
}
