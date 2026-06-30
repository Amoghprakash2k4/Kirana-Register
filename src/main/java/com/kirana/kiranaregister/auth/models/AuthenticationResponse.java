package com.kirana.kiranaregister.auth.models;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
/**
 * Model representing an authentication response containing access and refresh tokens.
 */
public class AuthenticationResponse {

    private String accessToken;  // Matches .accessToken() in Service
    private String refreshToken; // Matches .refreshToken() in Service
}
