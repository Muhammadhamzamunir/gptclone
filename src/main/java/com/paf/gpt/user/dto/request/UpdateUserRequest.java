package com.paf.gpt.user.dto.request;

import com.paf.gpt.user.entity.Role;
import jakarta.validation.constraints.Email;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateUserRequest {

    private String username;

    @Email(message = "Email must be valid")
    private String email;

    private String fullName;

    private Role role;
}
