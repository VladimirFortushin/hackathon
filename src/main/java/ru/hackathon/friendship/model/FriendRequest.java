package ru.hackathon.friendship.model;

import java.time.OffsetDateTime;

public record FriendRequest(
        long id,
        long senderId,
        long receiverId,
        FriendRequestStatus status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}