CREATE TABLE users (
    id uuid PRIMARY KEY,
    username varchar(80) NOT NULL UNIQUE,
    email varchar(120) NOT NULL,
    role varchar(20) NOT NULL
);
