package com.ehr.backend.auth.dto;

import com.ehr.backend.user.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(

        @NotBlank(message = "Full name is required")
        @Size(
                max = 100,
                message = "Full name can contain at most 100 characters"
        )
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "A valid email address is required")
        @Size(
                max = 150,
                message = "Email can contain at most 150 characters"
        )
        String email,

        @NotBlank(message = "Password is required")
        @Size(
                min = 8,
                max = 100,
                message = "Password must contain between 8 and 100 characters"
        )
        String password,

        @NotNull(message = "Role is required")
        Role role,

        @NotBlank(message = "Wallet address is required")
        @Pattern(
                regexp = "^0[xX][0-9a-fA-F]{40}$",
                message = "Wallet address must be a valid Ethereum address"
        )
        String walletAddress

) {
}