package com.foundry.backend.dto;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import java.util.List;

public record AuthUserResponse(
        String username,
        List<String> roles
) {
    public static AuthUserResponse from(Authentication authentication) {
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .sorted()
                .toList();
        return new AuthUserResponse(authentication.getName(), roles);
    }
}
