package com.spendly.spendlyapi.controller;

import com.spendly.spendlyapi.dto.UpdateCurrencyRequest;
import com.spendly.spendlyapi.dto.UpdateLanguageRequest;
import com.spendly.spendlyapi.dto.UserResponse;
import com.spendly.spendlyapi.service.AuthService;
import com.spendly.spendlyapi.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final AuthService authService;
    private final UserService userService;

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return authService.getCurrentUser(userId(jwt));
    }

    @PutMapping("/me/currency")
    public UserResponse changeCurrency(@AuthenticationPrincipal Jwt jwt,
                                       @Valid @RequestBody UpdateCurrencyRequest request) {
        return userService.changeCurrency(userId(jwt), request.currencyCode());
    }

    @PutMapping("/me/language")
    public UserResponse changeLanguage(@AuthenticationPrincipal Jwt jwt,
                                       @Valid @RequestBody UpdateLanguageRequest request) {
        return userService.changeLanguage(userId(jwt), request.languageCode());
    }

    @PostMapping("/me/onboarding/complete")
    public UserResponse completeOnboarding(@AuthenticationPrincipal Jwt jwt) {
        return userService.completeOnboarding(userId(jwt));
    }

    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}