package com.problemsharing.platform.service;

import com.problemsharing.platform.dto.AuthRequest;
import com.problemsharing.platform.exception.ApiException;
import com.problemsharing.platform.model.User;
import com.problemsharing.platform.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    /** SHA-256 of "password", Base64-encoded, as the old version of the app stored it. */
    private static final String OLD_HASH_OF_PASSWORD = "XohImNooBHFR0OVvjcYpJ3NgPQ1qq73WKhHvch0VQtg=";

    @Mock
    private UserRepository userRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4); // low cost keeps tests fast
    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder);
    }

    @Test
    void signupStoresABCryptHashAndNotThePassword() {
        when(userRepository.findByAlias("aswin")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(call -> call.getArgument(0));

        User user = authService.signup(request("aswin", "password"));

        assertThat(user.getPasswordHash()).startsWith("$2").doesNotContain("password");
        assertThat(passwordEncoder.matches("password", user.getPasswordHash())).isTrue();
    }

    @Test
    void signupRejectsAUsernameThatIsTaken() {
        when(userRepository.findByAlias("aswin")).thenReturn(Optional.of(user("aswin", "$2a$existing")));

        assertFails(() -> authService.signup(request("aswin", "password")), HttpStatus.CONFLICT);
        verify(userRepository, never()).save(any());
    }

    @Test
    void signupClaimsAnAnonymousAccountThatHasNoPassword() {
        User anonymous = user("Anon-1234", null);
        when(userRepository.findByAlias("Anon-1234")).thenReturn(Optional.of(anonymous));
        when(userRepository.save(anonymous)).thenReturn(anonymous);

        assertThat(authService.signup(request("Anon-1234", "password")).getPasswordHash()).startsWith("$2");
    }

    @Test
    void signupRejectsMissingOrTooLongPasswords() {
        assertFails(() -> authService.signup(request("aswin", " ")), HttpStatus.BAD_REQUEST);
        assertFails(() -> authService.signup(request("aswin", null)), HttpStatus.BAD_REQUEST);
        assertFails(() -> authService.signup(request("aswin", "x".repeat(73))), HttpStatus.BAD_REQUEST);
    }

    @Test
    void loginAcceptsTheRightPasswordAndRejectsAWrongOne() {
        User user = user("aswin", passwordEncoder.encode("password"));
        when(userRepository.findByAlias("aswin")).thenReturn(Optional.of(user));

        assertThat(authService.login(request("aswin", "password"))).isSameAs(user);
        assertFails(() -> authService.login(request("aswin", "wrong")), HttpStatus.UNAUTHORIZED);
        verify(userRepository, never()).save(any());
    }

    @Test
    void loginUpgradesAnOldSha256HashToBCrypt() {
        User user = user("aswin", OLD_HASH_OF_PASSWORD);
        when(userRepository.findByAlias("aswin")).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        authService.login(request("aswin", "password"));

        assertThat(user.getPasswordHash()).startsWith("$2");
        assertThat(authService.login(request("aswin", "password"))).isSameAs(user); // still works afterwards
        verify(userRepository).save(user); // upgraded only once
    }

    @Test
    void aWrongPasswordNeverUpgradesAnOldHash() {
        User user = user("aswin", OLD_HASH_OF_PASSWORD);
        when(userRepository.findByAlias("aswin")).thenReturn(Optional.of(user));

        assertFails(() -> authService.login(request("aswin", "wrong")), HttpStatus.UNAUTHORIZED);

        assertThat(user.getPasswordHash()).isEqualTo(OLD_HASH_OF_PASSWORD);
        verify(userRepository, never()).save(any());
    }

    @Test
    void loginGivesTheSameErrorForUnknownUsersAndAccountsWithoutAPassword() {
        when(userRepository.findByAlias("nobody")).thenReturn(Optional.empty());
        when(userRepository.findByAlias("Anon-1234")).thenReturn(Optional.of(user("Anon-1234", null)));

        assertFails(() -> authService.login(request("nobody", "password")), HttpStatus.UNAUTHORIZED);
        assertFails(() -> authService.login(request("Anon-1234", "password")), HttpStatus.UNAUTHORIZED);
    }

    private static void assertFails(Runnable action, HttpStatus status) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(ApiException.class,
                error -> assertThat(error.getStatus()).isEqualTo(status));
    }

    private static AuthRequest request(String alias, String password) {
        AuthRequest request = new AuthRequest();
        request.setAlias(alias);
        request.setPassword(password);
        return request;
    }

    private static User user(String alias, String hash) {
        User user = new User();
        user.setId(1L);
        user.setAlias(alias);
        user.setPasswordHash(hash);
        return user;
    }
}
