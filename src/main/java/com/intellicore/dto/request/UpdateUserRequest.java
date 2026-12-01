package com.intellicore.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Set;

@Data
public class UpdateUserRequest {

    @Email(message = "Invalid email format")
    @Size(max = 150)
    private String email;

    @Size(max = 100)
    private String fullName;

    private Boolean active;

    private Set<String> roles;

    @Size(min = 8, max = 100, message = "Password must be at least 8 characters")
    private String newPassword;
}
