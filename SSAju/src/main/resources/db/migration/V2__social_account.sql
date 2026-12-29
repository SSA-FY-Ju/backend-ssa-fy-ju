CREATE TABLE social_account (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    user_id     BIGINT       NOT NULL,
    provider    VARCHAR(20)  NOT NULL, -- KAKAO
    provider_id VARCHAR(255) NOT NULL,
    created_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_social_account_provider UNIQUE (provider, provider_id),
    CONSTRAINT fk_social_account_user FOREIGN KEY (user_id) REFERENCES users (id)
);

INSERT INTO social_account (user_id, provider, provider_id, created_at)
SELECT id, provider, provider_id, created_at FROM users;

ALTER TABLE users DROP CONSTRAINT uk_users_provider;
ALTER TABLE users DROP COLUMN provider;
ALTER TABLE users DROP COLUMN provider_id;
