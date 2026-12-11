package ru.hackathon.user.dto;

public record RegisterResponse(
        long id,
        String login,
        String referralCode,
        Long inviterId
) {
}