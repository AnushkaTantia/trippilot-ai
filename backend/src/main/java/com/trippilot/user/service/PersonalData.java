package com.trippilot.user.service;

import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

/** Everything that TripPilot knows about one person. What others wrote in shared trips is not part of it. */
@Service
public class PersonalData {

    private final CurrentUser currentUser;
    private final JdbcClient jdbc;
    private final JsonMapper json;

    PersonalData(CurrentUser currentUser, JdbcClient jdbc, JsonMapper json) {
        this.currentUser = currentUser;
        this.jdbc = jdbc;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> of(String email) {
        Long id = currentUser.require(email).getId();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("account", rows(id, """
                SELECT u.email, u.email_verified AS emailConfirmed, DATE(u.created_at) AS memberSince,
                    p.first_name AS firstName, p.last_name AS lastName, p.phone, p.bio
                FROM users u LEFT JOIN user_profiles p ON p.user_id = u.id WHERE u.id = ?"""));
        data.put("agreements", rows(id, """
                SELECT version AS termsAndPrivacyPolicyOf, agreed_at AS agreedAt
                FROM consents WHERE user_id = ? ORDER BY agreed_at"""));
        data.put("travelPreferences", rows(id, """
                SELECT travel_style AS travelStyle, preferred_transport AS transport,
                    preferred_budget_level AS comfort, dietary_preferences AS food,
                    accessibility_preferences AS accessibility, other_preferences AS other
                FROM user_preferences WHERE user_id = ?"""));
        data.put("travellers", rows(id, """
                SELECT v.name, v.birth_date AS dateOfBirth, v.gender, v.berth, v.seat, v.meal,
                    (SELECT GROUP_CONCAT(t.title SEPARATOR ', ') FROM trip_travellers x JOIN trips t ON t.id = x.trip_id
                     WHERE x.traveller_id = v.id) AS trips
                FROM travellers v WHERE v.user_id = ? ORDER BY v.id"""));
        List<Map<String, Object>> trips = rows(id, """
                SELECT t.id, t.title, t.origin, t.destination, t.start_date AS startDate, t.end_date AS endDate,
                    t.traveler_count AS travellers, t.estimated_budget AS budget, t.status, m.role AS yourRole,
                    m.preferences AS yourWishes, m.personal_budget AS yourBudget, DATE(t.created_at) AS createdOn
                FROM trips t JOIN trip_members m ON m.trip_id = t.id WHERE m.user_id = ? ORDER BY t.id""");
        trips.forEach(trip -> trip.put("plan", rows(trip.remove("id"), """
                SELECT d.itinerary_date AS date, i.start_time AS startTime, i.end_time AS endTime, i.title,
                    i.estimated_cost AS cost
                FROM itineraries v JOIN itinerary_days d ON d.itinerary_id = v.id
                JOIN itinerary_items i ON i.day_id = d.id
                WHERE v.trip_id = ? AND v.version = (SELECT MAX(version) FROM itineraries WHERE trip_id = v.trip_id)
                ORDER BY d.day_number, i.sort_order""")));
        data.put("trips", trips);
        data.put("bookings", rows(id, """
                SELECT t.title AS trip, b.title, b.starts_at AS startsAt, b.reference, b.amount,
                    b.ticket_status AS ticket, b.created_at AS createdAt
                FROM own_bookings b JOIN trips t ON t.id = b.trip_id WHERE b.booked_by = ? ORDER BY b.id"""));
        // The files themselves are too big for this list. They can be saved from the page of the trip.
        data.put("ticketsAndPapers", rows(id, """
                SELECT t.title AS trip, f.name, f.content_type AS kind, f.size AS bytes, f.created_at AS createdAt
                FROM trip_files f JOIN trips t ON t.id = f.trip_id WHERE f.user_id = ? ORDER BY f.id"""));
        data.put("payments", rows(id, """
                SELECT trip_title AS trip, total, refunded_amount AS paidBack, currency, status,
                    payment_id AS paymentId, created_at AS createdAt
                FROM checkouts WHERE user_id = ? ORDER BY id"""));
        data.put("costsYouPaid", rows(id, """
                SELECT t.title AS trip, e.title, e.amount, e.created_at AS createdAt
                FROM trip_expenses e JOIN trips t ON t.id = e.trip_id WHERE e.paid_by = ? ORDER BY e.id"""));
        data.put("yourSharesOfCosts", rows(id, """
                SELECT t.title AS trip, e.title, s.amount FROM expense_shares s
                JOIN trip_expenses e ON e.id = s.expense_id JOIN trips t ON t.id = e.trip_id
                WHERE s.user_id = ? ORDER BY e.id"""));
        data.put("comments", rows(id, """
                SELECT t.title AS trip, c.text, c.created_at AS createdAt
                FROM trip_comments c JOIN trips t ON t.id = c.trip_id WHERE c.user_id = ? ORDER BY c.id"""));
        data.put("votes", rows(id, """
                SELECT i.title, v.value FROM item_votes v JOIN itinerary_items i ON i.id = v.itinerary_item_id
                WHERE v.user_id = ? ORDER BY i.id"""));
        data.put("planning", rows(id, """
                SELECT initial_message AS request, status, DATE(created_at) AS createdOn
                FROM planning_sessions WHERE user_id = ? ORDER BY id"""));
        data.put("messagesWithThePlanner", rows(id, """
                SELECT m.role AS writtenBy, m.content AS text, m.created_at AS createdAt
                FROM planning_messages m JOIN planning_sessions s ON s.id = m.session_id
                WHERE s.user_id = ? ORDER BY m.id"""));
        data.put("useOfTheAssistant", rows(id, """
                SELECT DATE(created_at) AS date, SUM(input_tokens + output_tokens) AS tokens
                FROM ai_usage WHERE user_id = ? GROUP BY DATE(created_at) ORDER BY date"""));
        data.put("messagesToUs", rows(id, """
                SELECT reference, topic, message, created_at AS createdAt, answer
                FROM contact_messages WHERE user_id = ? ORDER BY id"""));
        data.put("whatOurTeamDidWithYourAccount", rows(id, """
                SELECT action, created_at AS createdAt FROM admin_actions WHERE user_id = ? ORDER BY id"""));
        data.put("whereYouAreSignedIn", rows(id, """
                SELECT device, renewed_at AS lastUsedAt FROM login_sessions WHERE user_id = ? ORDER BY id"""));
        return data;
    }

    private List<Map<String, Object>> rows(Object id, String sql) {
        return jdbc.sql(sql).param(id).query((row, number) -> values(row)).list();
    }

    private Map<String, Object> values(ResultSet row) throws SQLException {
        ResultSetMetaData columns = row.getMetaData();
        Map<String, Object> values = new LinkedHashMap<>();
        for (int column = 1; column <= columns.getColumnCount(); column++) {
            Object value = row.getObject(column);
            if (value != null) {
                values.put(columns.getColumnLabel(column), switch (value) {
                    case Number simple -> simple;
                    case Boolean simple -> simple;
                    // Dates stay as they are stored, and lists are readable.
                    default -> "JSON".equals(columns.getColumnTypeName(column))
                            ? json.readTree(row.getString(column)) : row.getString(column);
                });
            }
        }
        return values;
    }
}
