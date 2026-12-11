package ru.hackathon.user.dto;

public record RegisterRequest(
        String login,
        String referralCode
) {
}