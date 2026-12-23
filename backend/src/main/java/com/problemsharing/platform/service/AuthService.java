package com.problemsharing.platform.service;

import com.problemsharing.platform.dto.AuthRequest;
import com.problemsharing.platform.exception.ApiException;
import com.problemsharing.platform.model.User;
import com.problemsharing.platform.repository.UserRepository;
import com.problemsharing.platform.utils.LegacyPasswordHash;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Service
public class AuthService {

    /** BCrypt only accepts passwords of up to 72 bytes. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User signup(AuthRequest request) {
        requireCredentials(request);
        if (!fitsBCrypt(request.getPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password is too long");
        }

        User user = userRepository.findByAlias(request.getAlias()).orElseGet(() -> {
            User newUser = new User();
            newUser.setAlias(request.getAlias());
            return newUser;
        });
        // An existing user without a password is an anonymous account that can still be claimed.
        if (user.getPasswordHash() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "Username already exists");
        }
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        return userRepository.save(user);
    }

    public User login(AuthRequest request) {
        requireCredentials(request);
        User user = userRepository.findByAlias(request.getAlias())
                .filter(found -> passwordMatches(request.getPassword(), found.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid username or password"));

        // Upgrade accounts created before the move to BCrypt.
        if (LegacyPasswordHash.isLegacy(user.getPasswordHash()) && fitsBCrypt(request.getPassword())) {
            user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
            return userRepository.save(user);
        }
        return user;
    }

    private boolean passwordMatches(String password, String storedHash) {
        if (storedHash == null) {
            return false;
        }
        return LegacyPasswordHash.isLegacy(storedHash)
                ? LegacyPasswordHash.matches(password, storedHash)
                : passwordEncoder.matches(password, storedHash);
    }

    private void requireCredentials(AuthRequest request) {
        if (isBlank(request.getAlias()) || isBlank(request.getPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Username and password are required");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private boolean fitsBCrypt(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length <= MAX_PASSWORD_BYTES;
    }
}
