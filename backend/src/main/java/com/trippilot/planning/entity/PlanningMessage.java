package com.trippilot.planning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "planning_messages")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlanningMessage {

    public static final String USER = "USER";
    public static final String ASSISTANT = "ASSISTANT";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false)
    private Long sessionId;

    @Column(name = "sequence_number", nullable = false)
    private Integer sequenceNumber;

    @Column(nullable = false, length = 30)
    private String role;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    public PlanningMessage(Long sessionId, int sequenceNumber, String role, String content) {
        this.sessionId = sessionId;
        this.sequenceNumber = sequenceNumber;
        this.role = role;
        this.content = content;
    }
}
