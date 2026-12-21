CREATE TABLE users (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    provider          VARCHAR(20)  NOT NULL,
    provider_id       VARCHAR(255) NOT NULL,
    name              VARCHAR(255) NOT NULL,
    role              VARCHAR(20)  NOT NULL, -- USER, ADMIN
    terms_agreed_at   DATETIME(6)  NOT NULL,
    privacy_agreed_at DATETIME(6)  NOT NULL,
    deleted_at        DATETIME(6)  NULL,
    created_at        DATETIME(6)  NOT NULL,
    updated_at        DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_provider UNIQUE (provider, provider_id)
);

CREATE TABLE ticket (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    user_id    BIGINT      NOT NULL,
    quantity   INT         NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_ticket_user UNIQUE (user_id),
    CONSTRAINT fk_ticket_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE saju (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    user_id     BIGINT      NOT NULL,
    type        VARCHAR(30) NOT NULL, -- SAJU(관운), CAREER_CONSULTATION, COMPANY_COMPATIBILITY
    input_json  JSON        NOT NULL,
    result_json JSON        NOT NULL,
    created_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_saju_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE ticket_usage (
    id        BIGINT      NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT      NOT NULL,
    saju_id   BIGINT      NOT NULL,
    used_at   DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_ticket_usage_saju UNIQUE (saju_id),
    CONSTRAINT fk_ticket_usage_ticket FOREIGN KEY (ticket_id) REFERENCES ticket (id),
    CONSTRAINT fk_ticket_usage_saju FOREIGN KEY (saju_id) REFERENCES saju (id)
);

CREATE TABLE feedback (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    saju_id      BIGINT       NOT NULL,
    satisfaction VARCHAR(20)  NOT NULL, -- SATISFIED, DISSATISFIED
    content      VARCHAR(500) NULL,
    created_at   DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_feedback_saju UNIQUE (saju_id),
    CONSTRAINT fk_feedback_saju FOREIGN KEY (saju_id) REFERENCES saju (id)
);

-- 비밀번호와 토큰은 가린 뒤 저장한다.
CREATE TABLE audit (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    user_id       BIGINT       NULL,
    visitor_id    VARCHAR(36)  NULL,
    device        VARCHAR(20)  NOT NULL, -- MOBILE, DESKTOP
    ip_address    VARCHAR(45)  NULL,
    method        VARCHAR(10)  NOT NULL,
    path          VARCHAR(255) NOT NULL,
    request_json  JSON         NULL,
    status        INT          NOT NULL,
    response_json JSON         NULL,
    created_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_audit_user FOREIGN KEY (user_id) REFERENCES users (id)
);
