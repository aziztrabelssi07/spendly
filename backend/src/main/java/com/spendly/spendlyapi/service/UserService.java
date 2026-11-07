package com.spendly.spendlyapi.service;

import com.spendly.spendlyapi.dto.UserResponse;
import com.spendly.spendlyapi.entity.Currency;
import com.spendly.spendlyapi.entity.Language;
import com.spendly.spendlyapi.entity.User;
import com.spendly.spendlyapi.repository.CurrencyRepository;
import com.spendly.spendlyapi.repository.LanguageRepository;
import com.spendly.spendlyapi.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final CurrencyRepository currencyRepository;
    private final LanguageRepository languageRepository;

    @Transactional
    public UserResponse changeCurrency(Long userId, String currencyCode) {
        User user = findUser(userId);
        Currency currency = currencyRepository.findByCode(currencyCode.trim().toUpperCase())
                .filter(Currency::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Unknown or inactive currency"));
        user.changeCurrency(currency);
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse changeLanguage(Long userId, String languageCode) {
        User user = findUser(userId);
        Language language = languageRepository.findByCode(languageCode.trim().toLowerCase())
                .filter(Language::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Unknown or inactive language"));
        user.changeLanguage(language);
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse completeOnboarding(Long userId) {
        User user = findUser(userId);
        user.completeOnboarding();
        return UserResponse.from(user);
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "User not found"));
    }
}