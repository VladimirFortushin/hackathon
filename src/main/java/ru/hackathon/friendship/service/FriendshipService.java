
package ru.hackathon.friendship.service;

import ru.hackathon.common.database.TransactionManager;
import ru.hackathon.common.exception.ApiException;
import ru.hackathon.friendship.dto.FriendRequestResponse;
import ru.hackathon.friendship.dto.SendFriendRequest;
import ru.hackathon.friendship.model.FriendRequest;
import ru.hackathon.friendship.model.FriendRequestStatus;
import ru.hackathon.friendship.repository.FriendRequestRepository;
import ru.hackathon.friendship.repository.FriendshipRepository;
import ru.hackathon.user.dto.UserResponse;
import ru.hackathon.user.repository.UserRepository;

import java.util.List;
import java.util.Optional;

public final class FriendshipService {

    private final TransactionManager transactionManager;

    private final UserRepository userRepository;

    private final FriendRequestRepository friendRequestRepository;

    private final FriendshipRepository friendshipRepository;

    public FriendshipService(
            TransactionManager transactionManager,
            UserRepository userRepository,
            FriendRequestRepository friendRequestRepository,
            FriendshipRepository friendshipRepository
    )
    {
        this.transactionManager = transactionManager;
        this.userRepository = userRepository;
        this.friendRequestRepository = friendRequestRepository;
        this.friendshipRepository = friendshipRepository;
    }

    public FriendRequestResponse sendRequest(long senderId, SendFriendRequest request) {

        Long receiverId = request.receiverId();

        if (receiverId == null || receiverId <= 0) {

            throw new ApiException(
                    400,
                    "INVALID_RECEIVER_ID",
                    "Receiver ID must be a positive number"
            );
        }

        if (senderId == receiverId) {

            throw new ApiException(
                    400,
                    "SELF_FRIEND_REQUEST",
                    "Cannot send a friend request to yourself"
            );
        }

        return transactionManager.execute(connection -> {

            if (!userRepository.existsById(connection, receiverId)) {
                throw new ApiException(
                        404,
                        "USER_NOT_FOUND",
                        "Receiver not found"
                );
            }

            userRepository.lockPair(connection, senderId, receiverId);

            if (friendshipRepository.exists(connection, senderId, receiverId)) {

                throw new ApiException(
                        409,
                        "ALREADY_FRIENDS",
                        "Users are already friends"
                );
            }

            Optional<FriendRequest> existing = friendRequestRepository.findPendingBetween(connection, senderId, receiverId);

            if (existing.isPresent()) {
                FriendRequest pending = existing.get();
                if (pending.senderId() == senderId) {
                    return FriendRequestResponse.from(pending);
                }

                throw new ApiException(
                        409,
                        "OPPOSITE_REQUEST_EXISTS",
                        "An incoming friend request already exists"
                );
            }

            FriendRequest created = friendRequestRepository.insert(connection, senderId, receiverId);
            return FriendRequestResponse.from(created);
        });
    }

    public List<FriendRequestResponse> getIncoming(long userId) {

        return transactionManager.execute(connection ->
                friendRequestRepository
                        .findIncoming(connection, userId)
                        .stream()
                        .map(FriendRequestResponse::from)
                        .toList()
        );
    }

    public List<FriendRequestResponse> getOutgoing(long userId) {

        return transactionManager.execute(connection ->

                friendRequestRepository
                        .findOutgoing(connection, userId)
                        .stream()
                        .map(FriendRequestResponse::from)
                        .toList()
        );
    }

    public FriendRequestResponse accept(long userId, long requestId) {
        return changeStatus(userId, requestId, FriendRequestStatus.ACCEPTED);
    }

    public FriendRequestResponse reject(long userId, long requestId) {
        return changeStatus(userId, requestId, FriendRequestStatus.REJECTED);
    }

    public FriendRequestResponse cancel(long userId, long requestId) {
        return changeStatus(userId, requestId, FriendRequestStatus.CANCELLED);
    }

    private FriendRequestResponse changeStatus(
            long userId,
            long requestId,
            FriendRequestStatus targetStatus
    ) {

        return transactionManager.execute(connection -> {
            FriendRequest request = friendRequestRepository
                            .findById(connection, requestId)
                            .orElseThrow(this::requestNotFound);

           boolean allowed = targetStatus == FriendRequestStatus.CANCELLED
                            ? request.senderId() == userId
                            : request.receiverId() == userId;

            if (!allowed) {
                throw new ApiException(
                        403,
                        "FORBIDDEN",
                        "You cannot perform this action"
                );
            }

            userRepository.lockPair(connection, request.senderId(), request.receiverId());

            request = friendRequestRepository
                    .findById(connection, requestId)
                    .orElseThrow(this::requestNotFound);

            if (request.status() == targetStatus) {
                return FriendRequestResponse.from(request);
            }

            if (request.status() != FriendRequestStatus.PENDING) {
                throw new ApiException(
                        409,
                        "REQUEST_ALREADY_CLOSED",
                        "Friend request has already been closed"
                );
            }

            FriendRequest updated = friendRequestRepository.updateStatus(connection, requestId, targetStatus);

            if (targetStatus == FriendRequestStatus.ACCEPTED) {
                friendshipRepository.insert(connection, request.senderId(), request.receiverId());
            }
            return FriendRequestResponse.from(updated);
        });
    }

    public List<UserResponse> getFriends(long userId) {
        return transactionManager.execute(connection ->
                friendshipRepository.findFriends(connection, userId)
        );
    }

    public void deleteFriend(long userId, long friendId) {

        transactionManager.execute(connection -> {
            userRepository.lockPair(connection, userId, friendId);

            friendshipRepository.delete(connection, userId, friendId);
            return null;
        });
    }

    private ApiException requestNotFound() {

        return new ApiException(
                404,
                "FRIEND_REQUEST_NOT_FOUND",
                "Friend request not found"
        );
    }
}
