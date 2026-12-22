CREATE TABLE credentials (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL UNIQUE,
    username varchar(80) NOT NULL UNIQUE,
    password_hash varchar(100) NOT NULL,
    role varchar(20) NOT NULL
);
