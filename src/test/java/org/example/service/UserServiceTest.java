package org.example.service;

import org.example.entity.User;
import org.example.exception.InvalidCredentialsException;
import org.example.exception.UsernameTakenException;
import org.example.repository.UserRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    // A real encoder at the lowest cost, so hashing behaviour is tested rather than stubbed.
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    @Mock
    UserRepository userRepository;

    UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, passwordEncoder);
    }

    @Test
    void registerSavesCustomerWithHashedPassword() {
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(call -> call.getArgument(0));

        User user = register();

        assertEquals("sam", user.getUsername());
        assertEquals("Sam", user.getFirstName());
        assertEquals("Lee", user.getLastName());
        assertEquals("sam@example.com", user.getEmail());
        assertEquals("CUSTOMER", user.getRole());
        assertNotEquals("secret", user.getPass());
        assertTrue(passwordEncoder.matches("secret", user.getPass()));
    }

    @Test
    void registerRejectsTakenUsername() {
        when(userRepository.existsByUsername("sam")).thenReturn(true);

        assertThrows(UsernameTakenException.class, this::register);

        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void registerReportsLostUniqueConstraintRaceAsTaken() {
        ConstraintViolationException cause =
                new ConstraintViolationException("duplicate", new SQLException(), "users_username_key");
        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate", cause));

        assertThrows(UsernameTakenException.class, this::register);
    }

    @Test
    void registerPropagatesOtherDataErrors() {
        DataIntegrityViolationException failure = new DataIntegrityViolationException("value too long");
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(failure);

        assertSame(failure, assertThrows(DataIntegrityViolationException.class, this::register));
    }

    @Test
    void authenticateReturnsUserForMatchingPassword() {
        User stored = stored();

        assertSame(stored, userService.authenticate("sam", "secret"));
    }

    @Test
    void authenticateFailsIdenticallyForUnknownUserAndWrongPassword() {
        stored();
        when(userRepository.findByUsername("nobody")).thenReturn(Optional.empty());

        InvalidCredentialsException wrongPassword = assertThrows(InvalidCredentialsException.class,
                () -> userService.authenticate("sam", "wrong"));
        InvalidCredentialsException unknownUser = assertThrows(InvalidCredentialsException.class,
                () -> userService.authenticate("nobody", "secret"));

        assertEquals(wrongPassword.getMessage(), unknownUser.getMessage());
    }

    @Test
    void listUsersOrdersById() {
        List<User> users = List.of(new User());
        when(userRepository.findAll(Sort.by("userId"))).thenReturn(users);

        assertSame(users, userService.listUsers());
    }

    private User register() {
        return userService.register("sam", "secret", "Sam", "Lee", "sam@example.com");
    }

    private User stored() {
        User user = new User(7, "sam", passwordEncoder.encode("secret"), "Sam", "Lee", "sam@example.com", "CUSTOMER");
        when(userRepository.findByUsername("sam")).thenReturn(Optional.of(user));
        return user;
    }
}
