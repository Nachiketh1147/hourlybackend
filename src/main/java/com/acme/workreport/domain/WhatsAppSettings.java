package com.acme.workreport.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "whatsapp_settings")
public class WhatsAppSettings {

    public static final short SINGLETON_ID = 1;

    @Id
    private Short id = SINGLETON_ID;

    @Enumerated(EnumType.STRING)
    @Column(name = "recipient_type", nullable = false, length = 10)
    private RecipientType recipientType = RecipientType.PHONE;

    /** Phone in international format without "+" (e.g. 917411379828), or a WhatsApp group id. */
    @Column(nullable = false, length = 64)
    private String recipient;

    /** Second line of every report, e.g. "@Anagha Ma'am Ma'am". */
    @Column(nullable = false, length = 120)
    private String addressee;

    @Column(name = "team_name", nullable = false, length = 120)
    private String teamName;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}
