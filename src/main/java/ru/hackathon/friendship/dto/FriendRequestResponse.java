package ru.hackathon.friendship.dto;

import ru.hackathon.friendship.model.FriendRequest;

import java.time.OffsetDateTime;

public record FriendRequestResponse(
        long id,
        long senderId,
        long receiverId,
        String status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {

    public static FriendRequestResponse from(
            FriendRequest request
    ) {
        return new FriendRequestResponse(
                request.id(),
                request.senderId(),
                request.receiverId(),
                request.status().toDbValue(),
                request.createdAt(),
                request.updatedAt()
        );
    }
}