package com.trippilot.planning.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A plan made without an account. */
@Entity
@Table(name = "guest_plans")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GuestPlan {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 400)
    private String title;

    /** The TripPlan, as JSON. */
    @Column(nullable = false, columnDefinition = "json")
    private String plan;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "session_id")
    private Long sessionId;

    public GuestPlan(String id, String title, String plan, LocalDateTime expiresAt) {
        this.id = id;
        this.title = title;
        this.plan = plan;
        this.expiresAt = expiresAt;
    }

    public void replaceWith(String newTitle, String newPlan) {
        this.title = newTitle;
        this.plan = newPlan;
    }

    public void takenInto(Long planningSessionId) {
        this.sessionId = planningSessionId;
    }
}
