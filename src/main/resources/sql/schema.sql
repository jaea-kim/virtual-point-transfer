CREATE TABLE users
(
    id       BIGINT      NOT NULL AUTO_INCREMENT,
    login_id VARCHAR(50) NOT NULL,
    name     VARCHAR(50) NOT NULL,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_login_id UNIQUE (login_id)
);

CREATE TABLE point_wallet
(
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    user_id    BIGINT      NOT NULL,
    balance    BIGINT      NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_point_wallet PRIMARY KEY (id),
    CONSTRAINT uk_point_wallet_user_id UNIQUE (user_id),
    CONSTRAINT fk_point_wallet_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT ON UPDATE RESTRICT
);

CREATE TABLE transfer_request
(
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    user_id          BIGINT       NOT NULL,
    idempotency_key  VARCHAR(128) NOT NULL,
    receiver_user_id BIGINT       NOT NULL,
    amount           BIGINT       NOT NULL,
    status           VARCHAR(20)  NOT NULL,
    created_at       DATETIME(6)  NOT NULL,
    updated_at       DATETIME(6)  NOT NULL,
    CONSTRAINT pk_transfer_request PRIMARY KEY (id),
    CONSTRAINT uk_transfer_request_user_idempotency_key UNIQUE (user_id, idempotency_key),
    CONSTRAINT fk_transfer_request_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_transfer_request_receiver_user FOREIGN KEY (receiver_user_id) REFERENCES users (id) ON DELETE RESTRICT ON UPDATE RESTRICT
);

CREATE TABLE transfer
(
    id                  BIGINT      NOT NULL AUTO_INCREMENT,
    transfer_request_id BIGINT      NOT NULL,
    sender_wallet_id    BIGINT      NOT NULL,
    receiver_wallet_id  BIGINT      NOT NULL,
    amount              BIGINT      NOT NULL,
    sender_balance_after BIGINT NOT NULL,
    created_at          DATETIME(6) NOT NULL,
    CONSTRAINT pk_transfer PRIMARY KEY (id),
    CONSTRAINT uk_transfer_transfer_request_id UNIQUE (transfer_request_id),
    CONSTRAINT fk_transfer_transfer_request FOREIGN KEY (transfer_request_id) REFERENCES transfer_request (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_transfer_sender_wallet FOREIGN KEY (sender_wallet_id) REFERENCES point_wallet (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_transfer_receiver_wallet FOREIGN KEY (receiver_wallet_id) REFERENCES point_wallet (id) ON DELETE RESTRICT ON UPDATE RESTRICT
);

CREATE TABLE transfer_failure
(
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    transfer_request_id BIGINT       NOT NULL,
    failure_code        VARCHAR(50)  NOT NULL,
    failure_message     VARCHAR(255) NOT NULL,
    created_at          DATETIME(6)  NOT NULL,
    CONSTRAINT pk_transfer_failure PRIMARY KEY (id),
    CONSTRAINT uk_transfer_failure_transfer_request_id UNIQUE (transfer_request_id),
    CONSTRAINT fk_transfer_failure_transfer_request FOREIGN KEY (transfer_request_id) REFERENCES transfer_request (id) ON DELETE RESTRICT ON UPDATE RESTRICT
);
