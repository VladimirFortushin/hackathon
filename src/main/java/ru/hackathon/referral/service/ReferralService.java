
package ru.hackathon.referral.service;

import ru.hackathon.common.database.TransactionManager;
import ru.hackathon.common.exception.ApiException;
import ru.hackathon.referral.dto.ReferralCodeResponse;
import ru.hackathon.referral.dto.ReferralListResponse;
import ru.hackathon.referral.repository.ReferralRepository;
import ru.hackathon.user.dto.UserResponse;
import ru.hackathon.user.model.User;
import ru.hackathon.user.repository.UserRepository;

import java.util.List;

public final class ReferralService {

    private final TransactionManager transactionManager;

    private final UserRepository userRepository;

    private final ReferralRepository referralRepository;

    public ReferralService(
            TransactionManager transactionManager,
            UserRepository userRepository,
            ReferralRepository referralRepository
    ) {
        this.transactionManager = transactionManager;
        this.userRepository = userRepository;
        this.referralRepository = referralRepository;
    }

    public ReferralCodeResponse getReferralCode(long userId) {

        return transactionManager.execute(connection -> {

            User user = userRepository
                    .findById(connection, userId)
                    .orElseThrow(() -> new ApiException(
                            404,
                            "USER_NOT_FOUND",
                            "User not found"
                    ));

            return new ReferralCodeResponse(
                    user.referralCode()
            );
        });
    }

    public ReferralListResponse getReferrals(long userId) {

        return transactionManager.execute(connection -> {

            List<UserResponse> invitedUsers =
                    referralRepository.findInvitedUsers(
                            connection,
                            userId
                    );

            return new ReferralListResponse(
                    invitedUsers.size(),
                    invitedUsers
            );
        });
    }
}
