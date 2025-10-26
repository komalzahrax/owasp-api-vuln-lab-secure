package edu.nu.owaspapivulnlab.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class RegisterRequest {

    @NotBlank
    private String username;

    @NotBlank
    private String password;

    // ⚠️ Exclude sensitive fields like role, isAdmin, etc.
}
