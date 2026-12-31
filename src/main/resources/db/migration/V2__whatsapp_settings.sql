-- Where consolidated reports are sent and how the message opens. Single row, editable by the admin.
CREATE TABLE whatsapp_settings (
    id              SMALLINT PRIMARY KEY CHECK (id = 1),
    recipient_type  VARCHAR(10)  NOT NULL CHECK (recipient_type IN ('PHONE', 'GROUP')),
    recipient       VARCHAR(64)  NOT NULL,
    addressee       VARCHAR(120) NOT NULL,
    team_name       VARCHAR(120) NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
INSERT INTO whatsapp_settings (id, recipient_type, recipient, addressee, team_name)
VALUES (1, 'PHONE', '917411379828', '@Anagha Ma''am Ma''am', 'Java back-End Team');
