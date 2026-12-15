package com.financewise.dto;

public record UserProfileResponse(
        boolean authenticated,
        Long id,
        String fullName,
        String email,
        String preferredCurrency,
        String authProvider
) {
    public static UserProfileResponse anonymous() {
        return new UserProfileResponse(false, null, null, null, "USD", null);
    }
}
