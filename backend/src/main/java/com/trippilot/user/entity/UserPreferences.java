package com.trippilot.user.entity;

import java.util.List;

import com.trippilot.common.StringListConverter;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "user_preferences")
@Getter
@Setter
public class UserPreferences {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "travel_style", length = 50)
    private String travelStyle;

    @Column(name = "preferred_transport", length = 50)
    private String preferredTransport;

    @Column(name = "preferred_budget_level", length = 30)
    private String preferredBudgetLevel;

    @Convert(converter = StringListConverter.class)
    @Column(name = "dietary_preferences", columnDefinition = "json")
    private List<String> dietary = List.of();

    @Convert(converter = StringListConverter.class)
    @Column(name = "accessibility_preferences", columnDefinition = "json")
    private List<String> accessibility = List.of();
}
