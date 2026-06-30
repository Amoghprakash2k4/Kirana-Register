package com.kirana.kiranaregister.config;


import com.kirana.kiranaregister.auth.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@RequiredArgsConstructor
/**
 * ApplicationConfig
 * -----------------
 *
 * Configuration class for setting up authentication components.
 *
 * This class defines beans for:
 * - UserDetailsService: Loads user-specific data during authentication.
 * - AuthenticationProvider: Authenticates users using the UserDetailsService and PasswordEncoder.
 * - PasswordEncoder: Encodes passwords securely using BCrypt.
 * - AuthenticationManager: Manages authentication processes.
 */
public class ApplicationConfig {

    private final UserRepository userRepository;
    @Bean

    /**
     * UserDetailsService bean that retrieves user details by email.
     *
     * This service is used by Spring Security during authentication to load user-specific data.
     *
     * @return UserDetailsService implementation
     */
    public UserDetailsService userDetailsService(){
        return username -> userRepository.findByEmail(username).orElseThrow(()->new UsernameNotFoundException("Usern not found"))   ;
    }


    /**
     * AuthenticationProvider bean that uses DaoAuthenticationProvider.
     *
     * This provider authenticates users by retrieving user details from the UserDetailsService
     * and validating passwords using the PasswordEncoder.
     *
     * @return AuthenticationProvider implementation
     */
    @Bean
    public AuthenticationProvider authenticationProvider(){
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
        authProvider.setUserDetailsService(userDetailsService());
        authProvider.setPasswordEncoder(passwordEncoder());
        return  authProvider;
    }

    /**
     * PasswordEncoder bean that uses BCrypt for password hashing.
     *
     * This encoder is used to securely hash and verify user passwords.
     *
     * @return PasswordEncoder implementation
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }



    /**
     * AuthenticationManager bean that retrieves the authentication manager from the configuration.
     *
     * This manager is responsible for processing authentication requests.
     *
     * @param config AuthenticationConfiguration provided by Spring Security
     * @return AuthenticationManager implementation
     * @throws Exception if an error occurs while retrieving the authentication manager
     */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
