
package ru.hackathon.user.service;

import ru.hackathon.common.database.TransactionManager;
import ru.hackathon.common.exception.ApiException;
import ru.hackathon.referral.repository.ReferralRepository;
import ru.hackathon.user.dto.RegisterRequest;
import ru.hackathon.user.dto.RegisterResponse;
import ru.hackathon.user.dto.UserResponse;
import ru.hackathon.user.model.User;
import ru.hackathon.user.repository.UserRepository;

import java.util.Optional;

public final class UserService {

    private static final int MAX_LOGIN_LENGTH = 100;

    private static final int MAX_CODE_GENERATION_ATTEMPTS = 20;

    private final TransactionManager transactionManager;

    private final UserRepository userRepository;

    private final ReferralRepository referralRepository;

    private final ReferralCodeGenerator referralCodeGenerator;

    public UserService(
            TransactionManager transactionManager,
            UserRepository userRepository,
            ReferralRepository referralRepository,
            ReferralCodeGenerator referralCodeGenerator
    ) {
        this.transactionManager = transactionManager;
        this.userRepository = userRepository;
        this.referralRepository = referralRepository;
        this.referralCodeGenerator = referralCodeGenerator;
    }

    public RegisterResponse register(RegisterRequest request) {

        String login = validateLogin(request.login());

        return transactionManager.execute(connection -> {


            if (userRepository.findByLogin(connection, login)
                    .isPresent()) {

                throw loginAlreadyExists();
            }


            Long inviterId = null;

            if (request.referralCode() != null) {

                String referralCode = request.referralCode();

                if (!referralCode.matches("[A-Z0-9]{8}")) {

                    throw invalidReferralCode();
                }

                User inviter = userRepository
                        .findByReferralCode(connection, referralCode)
                        .orElseThrow(this::invalidReferralCode);

                inviterId = inviter.id();
            }


            for (int attempt = 0;
                 attempt < MAX_CODE_GENERATION_ATTEMPTS;
                 attempt++) {

                String generatedCode =
                        referralCodeGenerator.generate();

                Optional<User> insertedUser =
                        userRepository.insert(
                                connection,
                                login,
                                generatedCode
                        );

                if (insertedUser.isEmpty()) {

                    if (userRepository.findByLogin(connection, login)
                            .isPresent()) {

                        throw loginAlreadyExists();
                    }

                    continue;
                }

                User user = insertedUser.get();

                if (inviterId != null) {

                    referralRepository.insert(
                            connection,
                            inviterId,
                            user.id()
                    );
                }
                return new RegisterResponse(
                        user.id(),
                        user.login(),
                        user.referralCode(),
                        inviterId
                );
            }

            throw new ApiException(
                    500,
                    "REFERRAL_CODE_GENERATION_FAILED",
                    "Failed to generate a unique referral code"
            );
        });
    }

    public UserResponse getUser(long userId) {

        return transactionManager.execute(connection -> {

            User user = userRepository
                    .findById(connection, userId)
                    .orElseThrow(() -> new ApiException(
                            404,
                            "USER_NOT_FOUND",
                            "User not found"
                    ));

            return new UserResponse(
                    user.id(),
                    user.login()
            );
        });
    }

    private String validateLogin(String login) {

        if (login == null
                || login.isBlank()
                || login.length() > MAX_LOGIN_LENGTH) {

            throw new ApiException(
                    400,
                    "INVALID_LOGIN",
                    "Login must contain from 1 to 100 characters"
            );
        }

        return login.trim();
    }

    private ApiException loginAlreadyExists() {

        return new ApiException(
                409,
                "LOGIN_ALREADY_EXISTS",
                "User with this login already exists"
        );
    }

    private ApiException invalidReferralCode() {

        return new ApiException(
                400,
                "INVALID_REFERRAL_CODE",
                "Invalid or unknown referral code"
        );
    }
}
