package edu.nu.owaspapivulnlab.web;

import edu.nu.owaspapivulnlab.model.AppUser;
import edu.nu.owaspapivulnlab.dto.AppUserDTO;
import edu.nu.owaspapivulnlab.repo.AppUserRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.Collectors;

/**
 * ✅ User Controller
 * Handles viewing, creating, and managing users safely.
 * - Admin can view/delete all users.
 * - Regular users can view only their own account.
 * - Prevents role escalation when creating users.
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    @Autowired
    private AppUserRepository userRepository;

    /**
     * ✅ Get all users (Admin only)
     */
    @GetMapping
    public ResponseEntity<?> getAllUsers(Authentication auth) {
        if (auth == null || auth.getAuthorities() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("{\"error\":\"Authentication required\"}");
        }

        boolean isAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        if (!isAdmin) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("{\"error\":\"Access denied — Admin only\"}");
        }

        List<AppUserDTO> users = userRepository.findAll()
                .stream()
                .map(AppUserDTO::new)
                .collect(Collectors.toList());

        return ResponseEntity.ok(users);
    }

    /**
     * ✅ Get a specific user (self or admin)
     */
    @GetMapping("/{id}")
    public ResponseEntity<?> getUser(@PathVariable Long id, Authentication auth) {
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("{\"error\":\"Authentication required\"}");
        }

        AppUser target = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        String currentUsername = auth.getName();
        boolean isAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        // Non-admins can only access their own data
        if (!isAdmin && !target.getUsername().equalsIgnoreCase(currentUsername)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("{\"error\":\"Access denied — you can only view your own data\"}");
        }

        return ResponseEntity.ok(new AppUserDTO(target));
    }

    /**
     * ✅ Create a new user safely (no role escalation)
     */
    @PostMapping
    public ResponseEntity<?> createUser(@RequestBody AppUser newUser) {
        // Prevent role escalation attempts
        if ("ADMIN".equalsIgnoreCase(newUser.getRole())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("{\"error\": \"Unauthorized access\"}");
        }

        // Default role: USER
        if (newUser.getRole() == null || newUser.getRole().isBlank()) {
            newUser.setRole("USER");
        }

        userRepository.save(newUser);
        return ResponseEntity.status(HttpStatus.CREATED).body(new AppUserDTO(newUser));
    }

    /**
     * ✅ Delete a user (Admin only)
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable Long id, Authentication auth) {
        if (auth == null || auth.getAuthorities() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("{\"error\":\"Authentication required\"}");
        }

        boolean isAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        if (!isAdmin) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("{\"error\":\"Access denied — Admin only\"}");
        }

        AppUser target = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        userRepository.delete(target);
        return ResponseEntity.ok("{\"message\":\"User deleted successfully\"}");
    }
}
