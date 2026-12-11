package ru.hackathon.user.model;

public record User(
        long id,
        String login,
        String referralCode
) {
}