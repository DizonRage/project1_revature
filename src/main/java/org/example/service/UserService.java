package org.example.service;

import org.example.entity.User;
import org.example.exception.InvalidCredentialsException;
import org.example.exception.UsernameTakenException;
import org.example.repository.UserRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

    private static final String BAD_CREDENTIALS = "Invalid username or password";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // Create a CUSTOMER with a hashed password; UsernameTakenException if the username exists. @Transactional: yes (check + insert, plus a unique constraint).
    @Transactional
    public User register(String username, String password, String firstName, String lastName, String email) {
        if (userRepository.existsByUsername(username)) {
            throw usernameTaken(username);
        }
        User user = new User(username, passwordEncoder.encode(password), firstName, lastName, email, "CUSTOMER");
        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // A concurrent registration can pass the check above and lose on the unique constraint.
            if (e.getCause() instanceof ConstraintViolationException) {
                throw usernameTaken(username);
            }
            throw e;
        }
    }

    // Return the user whose password matches; InvalidCredentialsException (same message for unknown user or wrong password). @Transactional: no.
    public User authenticate(String username, String password) {
        return userRepository.findByUsername(username)
                .filter(user -> passwordEncoder.matches(password, user.getPass()))
                .orElseThrow(() -> new InvalidCredentialsException(BAD_CREDENTIALS));
    }

    // Return all users ordered by id (admin only, checked in the controller); no exceptions. @Transactional: no.
    public List<User> listUsers() {
        return userRepository.findAll(Sort.by("userId"));
    }

    private UsernameTakenException usernameTaken(String username) {
        return new UsernameTakenException("Username " + username + " is already taken");
    }
}
