package com.fintrack.service;

import com.fintrack.entity.Category;
import com.fintrack.entity.User;
import com.fintrack.exception.BadRequestException;
import com.fintrack.exception.ResourceNotFoundException;
import com.fintrack.repository.CategoryRepository;
import com.fintrack.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<Category> getCategories(Long userId, Category.CategoryType type) {
        if (type != null) {
            return categoryRepository.findAvailableForUserAndType(userId, type);
        }
        return categoryRepository.findAllAvailableForUser(userId);
    }

    @Transactional
    public Category createCategory(Long userId, String name, Category.CategoryType type, String icon, String color) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Category category = Category.builder()
                .user(user)
                .name(name.trim())
                .type(type)
                .icon(icon != null ? icon : "tag")
                .color(color != null ? color : "#6366F1")
                .isDefault(false)
                .build();

        return categoryRepository.save(category);
    }

    @Transactional
    public void deleteCategory(Long userId, Long categoryId) {
        Category category = categoryRepository.findByIdAndUserId(categoryId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found or not customizable"));

        if (category.isDefault()) {
            throw new BadRequestException("System default categories cannot be deleted");
        }

        categoryRepository.delete(category);
    }
}
