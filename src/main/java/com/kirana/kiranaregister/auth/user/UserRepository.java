package com.kirana.kiranaregister.auth.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.kirana.kiranaregister.auth.user.User;
import java.util.Optional;
/**
 * UserRepository
 * --------------
 *
 * Repository for accessing User entities.
 *
 * Used during:
 * - Authentication
 * - Authorization
 * - Token validation
 */
@Repository
public interface UserRepository extends JpaRepository <User, Integer> {

    Optional<User> findByEmail(String email);
}
