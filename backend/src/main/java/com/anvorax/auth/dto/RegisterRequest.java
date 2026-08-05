package com.anvorax.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
		@NotBlank(message = "Email is required")
		@Email(message = "Email must be valid")
		@Size(max = 320)
		String email,

		@NotBlank(message = "Username is required")
		@Size(min = 3, max = 30, message = "Username must be between 3 and 30 characters")
		@Pattern(regexp = "^[a-zA-Z0-9_.]+$", message = "Username may only contain letters, digits, underscore and dot")
		String username,

		@NotBlank(message = "Password is required")
		@Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
		String password,

		@Size(max = 80) String displayName) {
}
