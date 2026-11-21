package com.spendly.spendlyapi.service;

import com.spendly.spendlyapi.dto.CategoryResponse;
import com.spendly.spendlyapi.entity.User;
import com.spendly.spendlyapi.repository.CategoryTranslationRepository;
import com.spendly.spendlyapi.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final UserRepository userRepository;
    private final CategoryTranslationRepository translationRepository;

    /** All categories, named in the user's own language. */
    @Transactional(readOnly = true)
    public List<CategoryResponse> listForUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        return translationRepository.findAllForLanguage(user.getLanguage().getId())
                .stream().map(CategoryResponse::from).toList();
    }
}
