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
 * Model representing a user registration request with username, email, and password.
 */
public class RegisterRequest {
    private String username;
    private String email;
    private String password;

        // Added helper for manual validation
        public boolean isPasswordSecure() {
            if (password == null) return false;
            String regex = "^(?=.*[0-9])(?=.*[A-Z])(?=.*[@#$%^&+=!])(?=\\S+$).{8,}$";
            return password.matches(regex);
        }
    }
