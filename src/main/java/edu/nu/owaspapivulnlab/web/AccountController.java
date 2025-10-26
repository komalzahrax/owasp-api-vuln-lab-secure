package edu.nu.owaspapivulnlab.web;

import edu.nu.owaspapivulnlab.dto.CreateAccountRequest;
import edu.nu.owaspapivulnlab.dto.AccountDTO;
import edu.nu.owaspapivulnlab.model.Account;
import edu.nu.owaspapivulnlab.model.AppUser;
import edu.nu.owaspapivulnlab.repo.AccountRepository;
import edu.nu.owaspapivulnlab.repo.AppUserRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

/**
 * ✅ Secure Account Controller
 * - Enforces input validation (@Valid)
 * - Prevents unauthorized or excessive access
 * - Ensures only owners can view or create accounts
 */
@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountRepository accountRepo;
    private final AppUserRepository userRepo;

    public AccountController(AccountRepository accountRepo, AppUserRepository userRepo) {
        this.accountRepo = accountRepo;
        this.userRepo = userRepo;
    }

    /**
     * ✅ Create new account safely with input validation
     * - Requires authentication
     * - Uses @Valid to validate request fields
     * - Rejects invalid or excessive numeric values
     */
    @PostMapping
    public ResponseEntity<?> createAccount(@Valid @RequestBody CreateAccountRequest req, Authentication auth) {
        // 1️⃣ Check authentication
        if (auth == null || !auth.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthorized access");
        }

        // 2️⃣ Get current user from auth
        String username = auth.getName();
        AppUser user = userRepo.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // 3️⃣ Double-check input manually (extra layer, even if @Valid exists)
        if (req.getBalance() == null || req.getBalance() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Balance must be positive");
        }

        if (req.getBalance() > 1_000_000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Balance exceeds maximum allowed limit");
        }

        // 4️⃣ Create new account entity
        Account account = new Account();
        account.setAccountNumber(req.getAccountNumber());
        account.setBalance(req.getBalance());
        account.setOwner(user);

        // 5️⃣ Save account safely
        accountRepo.save(account);

        // 6️⃣ Return DTO response
        return ResponseEntity.status(HttpStatus.CREATED).body(toDTO(account));
    }

    /**
     * ✅ Retrieve the current user’s own account
     * - Ensures user owns the account
     */
    @GetMapping("/mine")
    public ResponseEntity<?> getOwnAccount(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthorized access");
        }

        String username = auth.getName();
        AppUser user = userRepo.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Optional<Account> account = accountRepo.findAll().stream()
                .filter(a -> a.getOwner() != null && a.getOwner().getId().equals(user.getId()))
                .findFirst();

        if (account.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No account found");
        }

        return ResponseEntity.ok(toDTO(account.get()));
    }

    /**
     * ✅ Retrieve account by ID
     * - Enforces strict ownership
     * - Prevents IDOR (Insecure Direct Object Reference)
     */
    @GetMapping("/{id}")
    public ResponseEntity<?> getAccountById(@PathVariable Long id, Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthorized access");
        }

        String username = auth.getName();
        AppUser user = userRepo.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Account account = accountRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));

        // Ownership enforcement
        if (account.getOwner() == null || !account.getOwner().getId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied — not your account");
        }

        return ResponseEntity.ok(toDTO(account));
    }

    /** ✅ Safely convert to DTO before sending response */
    private AccountDTO toDTO(Account account) {
        AccountDTO dto = new AccountDTO();
        dto.setId(account.getId());
        dto.setAccountNumber(account.getAccountNumber());
        dto.setBalance(account.getBalance());
        return dto;
    }
}
