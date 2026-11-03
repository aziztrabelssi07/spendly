CREATE TABLE language (
                          id BIGSERIAL PRIMARY KEY,
                          code VARCHAR(10) NOT NULL UNIQUE,
                          name VARCHAR(50) NOT NULL,
                          native_name VARCHAR(50) NOT NULL,
                          rtl BOOLEAN NOT NULL DEFAULT FALSE,
                          active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE currency (
                          id BIGSERIAL PRIMARY KEY,
                          code VARCHAR(3) NOT NULL UNIQUE,
                          symbol VARCHAR(10) NOT NULL,
                          name VARCHAR(50) NOT NULL,
                          active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE users (
                       id BIGSERIAL PRIMARY KEY,
                       email VARCHAR(255) NOT NULL UNIQUE,
                       password VARCHAR(255) NOT NULL,
                       name VARCHAR(100) NOT NULL,
                       currency_id BIGINT NOT NULL REFERENCES currency(id),
                       language_id BIGINT NOT NULL REFERENCES language(id)
);