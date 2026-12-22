CREATE TABLE conversations (
    user_id uuid PRIMARY KEY,
    username varchar(120),
    last_message_at timestamp(6) with time zone NOT NULL,
    last_message_text varchar(200),
    last_admin_reply_at timestamp(6) with time zone
);

CREATE TABLE chat_messages (
    id uuid PRIMARY KEY,
    conversation_user_id uuid NOT NULL,
    sender_id uuid,
    sender_name varchar(120),
    source varchar(20) NOT NULL,
    text varchar(2000) NOT NULL,
    sent_at timestamp(6) with time zone NOT NULL
);

CREATE INDEX idx_chat_conversation_time ON chat_messages (conversation_user_id, sent_at);
