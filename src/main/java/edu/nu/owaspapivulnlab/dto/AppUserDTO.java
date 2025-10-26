package edu.nu.owaspapivulnlab.dto;

import edu.nu.owaspapivulnlab.model.AppUser;

/**
 * Safe DTO for user responses (prevents exposing password, role, etc.)
 */
public class AppUserDTO {
    private Long id;
    private String username;
    private String email;

    public AppUserDTO() {
        // Default constructor for JSON serialization
    }

    public AppUserDTO(AppUser user) {
        this.id = user.getId();
        this.username = user.getUsername();
        this.email = user.getEmail();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
}
