package com.spendly.spendlyapi.service;

import com.spendly.spendlyapi.dto.LoginRequest;
import com.spendly.spendlyapi.dto.LoginResponse;
import com.spendly.spendlyapi.dto.RegisterRequest;
import com.spendly.spendlyapi.dto.UserResponse;
import com.spendly.spendlyapi.entity.Currency;
import com.spendly.spendlyapi.entity.Language;
import com.spendly.spendlyapi.entity.User;
import com.spendly.spendlyapi.repository.CurrencyRepository;
import com.spendly.spendlyapi.repository.LanguageRepository;
import com.spendly.spendlyapi.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String DEFAULT_LANGUAGE_CODE = "en";
    private static final String DEFAULT_CURRENCY_CODE = "TND";
    private final JwtService jwtService;

    private final UserRepository userRepository;
    private final LanguageRepository languageRepository;
    private final CurrencyRepository currencyRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public User register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "An account with this email already exists");
        }

        Language language = languageRepository.findByCode(DEFAULT_LANGUAGE_CODE)
                .orElseThrow(() -> new IllegalStateException(
                        "Default language not found: " + DEFAULT_LANGUAGE_CODE));
        Currency currency = currencyRepository.findByCode(DEFAULT_CURRENCY_CODE)
                .orElseThrow(() -> new IllegalStateException(
                        "Default currency not found: " + DEFAULT_CURRENCY_CODE));

        User user = new User(
                email,
                passwordEncoder.encode(request.password()),
                request.name().trim(),
                currency,
                language);

        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        return new LoginResponse(jwtService.generateToken(user), toResponse(user));
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        return toResponse(user);
    }

    private UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getName(),
                user.getCurrency().getCode(), user.getLanguage().getCode());
    }
}