
CREATE TABLE users (
                       id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                       login VARCHAR(100) NOT NULL,
                       referral_code VARCHAR(8) NOT NULL,
                       created_at TIMESTAMPTZ NOT NULL DEFAULT now(),

                       CONSTRAINT uq_users_login UNIQUE (login),
                       CONSTRAINT uq_users_referral_code UNIQUE (referral_code),
                       CONSTRAINT chk_users_login CHECK (length(trim(login)) > 0),
                       CONSTRAINT chk_users_referral_code
                           CHECK (referral_code ~ '^[A-Z0-9]{8}$')
    );


CREATE TABLE referrals (
                           id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                           inviter_id BIGINT NOT NULL REFERENCES users(id),
                           invited_id BIGINT NOT NULL REFERENCES users(id),
                           created_at TIMESTAMPTZ NOT NULL DEFAULT now(),

                           CONSTRAINT uq_referrals_invited UNIQUE (invited_id),
                           CONSTRAINT chk_referrals_not_self
                               CHECK (inviter_id <> invited_id)
);

CREATE INDEX idx_referrals_inviter
    ON referrals(inviter_id);


CREATE TABLE friend_requests (
                                 id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                 sender_id BIGINT NOT NULL REFERENCES users(id),
                                 receiver_id BIGINT NOT NULL REFERENCES users(id),
                                 status VARCHAR(10) NOT NULL DEFAULT 'pending',
                                 created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
                                 updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),

                                 CONSTRAINT chk_friend_requests_not_self
                                     CHECK (sender_id <> receiver_id),

                                 CONSTRAINT chk_friend_requests_status
                                     CHECK (status IN (
                                                       'pending',
                                                       'accepted',
                                                       'rejected',
                                                       'cancelled'
                                         ))
);

CREATE UNIQUE INDEX uq_pending_friend_request
    ON friend_requests (
                        LEAST(sender_id, receiver_id),
                        GREATEST(sender_id, receiver_id)
        )
    WHERE status = 'pending';

CREATE INDEX idx_friend_requests_receiver
    ON friend_requests(receiver_id, status);

CREATE INDEX idx_friend_requests_sender
    ON friend_requests(sender_id, status);


CREATE TABLE friendships (
                             user_id_1 BIGINT NOT NULL REFERENCES users(id),
                             user_id_2 BIGINT NOT NULL REFERENCES users(id),
                             created_at TIMESTAMPTZ NOT NULL DEFAULT now(),

                             PRIMARY KEY (user_id_1, user_id_2),

                             CONSTRAINT chk_friendships_order
                                 CHECK (user_id_1 < user_id_2)
);

CREATE INDEX idx_friendships_user_2
    ON friendships(user_id_2);
