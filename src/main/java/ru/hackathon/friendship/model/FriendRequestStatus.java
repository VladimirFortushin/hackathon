package ru.hackathon.friendship.model;

import java.util.Locale;

public enum FriendRequestStatus {

    PENDING,
    ACCEPTED,
    REJECTED,
    CANCELLED;

    public String toDbValue() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static FriendRequestStatus fromDbValue(String value) {
        return valueOf(value.toUpperCase(Locale.ROOT));
    }
}