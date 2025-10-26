package edu.nu.owaspapivulnlab.dto;

import jakarta.validation.constraints.*;

public class CreateAccountRequest {

    @NotBlank(message = "Account number cannot be blank")
    @Pattern(regexp = "^[A-Z]{3}\\d{4,6}$", message = "Account number must be in format like ACC1001")
    private String accountNumber;

    @NotNull(message = "Balance cannot be null")
    @DecimalMin(value = "0.0", inclusive = false, message = "Balance must be positive")
    @DecimalMax(value = "1000000.0", message = "Balance exceeds maximum allowed value")
    private Double balance;

    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }

    public Double getBalance() { return balance; }
    public void setBalance(Double balance) { this.balance = balance; }
}
