package com.paf.gpt.auth.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuthResponse {

    private Long id;
    private String token;
    private String tokenType = "Bearer";
    private String username;
    private String email;
    private String role;
}
