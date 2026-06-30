package com.kirana.kiranaregister.auth.models;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
/**
 * Model representing a refresh token request.
 */
public class RefreshTokenRequest {
    private String token;
}