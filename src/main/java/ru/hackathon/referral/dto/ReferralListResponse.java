package ru.hackathon.referral.dto;

import ru.hackathon.user.dto.UserResponse;

import java.util.List;

public record ReferralListResponse(
        int total,
        List<UserResponse> items
) {
}