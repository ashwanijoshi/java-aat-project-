package com.fintrack.controller;

import com.fintrack.dto.ApiResponse;
import com.fintrack.entity.Category;
import com.fintrack.security.UserPrincipal;
import com.fintrack.service.CategoryService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<Category>>> getCategories(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Category.CategoryType type) {
        List<Category> categories = categoryService.getCategories(principal.getId(), type);
        return ResponseEntity.ok(ApiResponse.success(categories));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Category>> createCategory(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody CreateCategoryRequest req) {
        Category category = categoryService.createCategory(principal.getId(), req.getName(), req.getType(), req.getIcon(), req.getColor());
        return ResponseEntity.ok(ApiResponse.success(category, "Category created successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCategory(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        categoryService.deleteCategory(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.success(null, "Category deleted successfully"));
    }

    @Data
    public static class CreateCategoryRequest {
        private String name;
        private Category.CategoryType type;
        private String icon;
        private String color;
    }
}
