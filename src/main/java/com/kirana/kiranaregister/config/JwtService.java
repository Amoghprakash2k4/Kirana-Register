package com.kirana.kiranaregister.config;

import com.kirana.kiranaregister.auth.user.User; //
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import java.security.Key;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;


/** * JwtService
 * ----------
 *
 * Service for generating and validating JSON Web Tokens (JWT).
 *
 * Responsibilities include:
 * - Token creation with user details
 * - Claim extraction
 * - Token validation
 *
 * NOTE:
 * Tokens are signed using a secret key to ensure integrity and authenticity.
 */
@Service
public class JwtService {

    private static final String SECRET_KEY =
            "ee23xLdeA2RUs1QSHLcVvl0K9oGdGGiFHGF0h2efyqAr7OcfB7HIDkxs0r6EePcd"; //

    // CHANGED: Renamed for clarity, though it extracts the 'Subject'
    public String extractUserId(String token) {
        return extractClaims(token, Claims::getSubject);
    }
    /**
     * Generic method to extract any claim from the JWT.
     *
     * @param token          The JWT token
     * @param claimsResolver Function to extract specific claim
     * @param <T>            Type of the claim to be returned
     * @return Extracted claim of type T
     */
    public <T> T extractClaims(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }


    /** * Generates a JWT token for the given user details.
     *
     * @param userDetails UserDetails object containing user information
     * @return Generated JWT token as a String
     */
    public String generateToken(UserDetails userDetails) {
        Map<String, Object> extraClaims = new HashMap<>();
        extraClaims.put("roles", userDetails.getAuthorities());
        return generateToken(extraClaims, userDetails);
    }

    /** * Validates the JWT token against the provided user details.
     *
     * @param token       The JWT token to validate
     * @param userDetails UserDetails object to validate against
     * @return true if the token is valid, false otherwise
     */
    public boolean isTokenvalid(String token, UserDetails userDetails) {
        final String userIdFromToken = extractUserId(token);
        // Cast UserDetails to your custom User entity to get the ID
        User user = (User) userDetails;

        return (userIdFromToken.equals(String.valueOf(user.getId()))) && !isTokenExpired(token);
    }
    /** * Checks if the JWT token has expired.*/
    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }



    /** * Extracts the expiration date from the JWT token.*/
    private Date extractExpiration(String token) {
        return extractClaims(token, Claims::getExpiration);
    }


    /** * Generates a JWT token with extra claims for the given user details.
     *
     * @param extraClaims Additional claims to include in the token
     * @param userDetails UserDetails object containing user information
     * @return Generated JWT token as a String
     */
    public String generateToken(
            Map<String, Object> extraClaims,
            UserDetails userDetails
    ) {
        // CHANGED: Cast to User to access the ID
        User user = (User) userDetails;

        return Jwts.builder()
                .setClaims(extraClaims)
                // CHANGED: Set Subject to User ID (converted to String)
                .setSubject(String.valueOf(user.getId()))
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + 1000 * 60 * 15 ))
                .signWith(getSignInKey(), SignatureAlgorithm.HS256)
                .compact();
    }


    /** * Extracts all claims from the JWT token.*/
    private Claims extractAllClaims(String token) {
        return Jwts
                .parserBuilder()
                .setSigningKey(getSignInKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }
    /** * Retrieves the signing key for JWT token operations.*/
    private Key getSignInKey() {
        byte[] keyBytes = Base64.getDecoder().decode(SECRET_KEY);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}