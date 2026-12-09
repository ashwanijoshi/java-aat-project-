package com.fintrack.dto.auth;

import lombok.Data;

@Data
public class UpdateProfileRequest {
    private String fullName;
    private String currency;
    private String timezone;
    private String theme;
    private String avatarUrl;
}
