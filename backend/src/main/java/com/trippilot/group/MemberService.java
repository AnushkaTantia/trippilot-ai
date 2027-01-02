package com.trippilot.group;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.common.exception.ConflictException;
import com.trippilot.common.exception.TripNotFoundException;
import com.trippilot.events.Outbox;
import com.trippilot.trip.entity.TripMember;
import com.trippilot.trip.entity.TripRole;
import com.trippilot.trip.repository.TripMemberRepository;
import com.trippilot.trip.service.TripAccess;
import com.trippilot.user.service.CurrentUser;

/** Who is on a trip, and how they get there. */
@Service
public class MemberService {

    public record Member(Long userId, String name, String role, String preferences, BigDecimal personalBudget,
            boolean you) { }

    public record Invitation(Long tripId, String tripTitle, String role) { }

    private record MemberRow(Long userId, String name, String role, String preferences,
            BigDecimal personalBudget) { }

    private static final int INVITATION_DAYS = 7;

    private final JdbcClient jdbc;
    private final TripMemberRepository members;
    private final TripAccess access;
    private final CurrentUser currentUser;
    private final Outbox outbox;
    private final ExpenseService expenses;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public MemberService(JdbcClient jdbc, TripMemberRepository members, TripAccess access,
            CurrentUser currentUser, Outbox outbox, ExpenseService expenses, Clock clock) {
        this.jdbc = jdbc;
        this.members = members;
        this.access = access;
        this.currentUser = currentUser;
        this.outbox = outbox;
        this.expenses = expenses;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Member> list(String email, Long tripId) {
        Long userId = access.requireMember(email, tripId);
        return jdbc.sql("""
                SELECT m.user_id, COALESCE(NULLIF(TRIM(CONCAT_WS(' ', p.first_name, p.last_name)), ''), u.email)
                    AS name, m.role, m.preferences, m.personal_budget
                FROM trip_members m JOIN users u ON u.id = m.user_id
                LEFT JOIN user_profiles p ON p.user_id = u.id
                WHERE m.trip_id = ? ORDER BY m.id
                """).param(tripId).query(MemberRow.class).list().stream()
                .map(row -> new Member(row.userId(), row.name(), row.role(), row.preferences(),
                        row.personalBudget(), row.userId().equals(userId))).toList();
    }

    /** Returns a secret for a link that anyone can use to join, until it expires. */
    @Transactional
    public String invite(String email, Long tripId, TripRole role) {
        access.requireOwner(email, tripId);
        if (role == TripRole.OWNER) {
            throw new IllegalArgumentException("A trip has one owner");
        }
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        jdbc.sql("INSERT INTO trip_invitations (trip_id, token_hash, role, expires_at) VALUES (?, ?, ?, ?)")
                .params(tripId, hash(token), role.name(), now().plusDays(INVITATION_DAYS)).update();
        return token;
    }

    public Invitation invitation(String token) {
        return jdbc.sql("""
                SELECT i.trip_id, t.title AS trip_title, i.role FROM trip_invitations i
                JOIN trips t ON t.id = i.trip_id WHERE i.token_hash = ? AND i.expires_at > ?
                """).params(hash(token), now()).query(Invitation.class).optional()
                .orElseThrow(() -> new TripNotFoundException("This invitation is not valid any more"));
    }

    @Transactional
    public Long join(String email, String token) {
        Invitation invitation = invitation(token);
        Long userId = currentUser.require(email).getId();
        if (members.findByTripIdAndUserId(invitation.tripId(), userId).isEmpty()) {
            members.saveAndFlush(new TripMember(invitation.tripId(), userId, TripRole.valueOf(invitation.role())));
            String name = list(email, invitation.tripId()).stream().filter(Member::you)
                    .findFirst().orElseThrow().name();
            boolean hasCosts = expenses.joined(invitation.tripId(), userId);
            outbox.add(Outbox.TRIP_TOPIC, "MemberJoined", invitation.tripId(),
                    Map.of("name", name, "hasCosts", hasCosts));
        }
        return invitation.tripId();
    }

    /** The owner can remove anyone else; everyone else can leave. */
    @Transactional
    public void remove(String email, Long tripId, Long memberId) {
        Long userId = access.requireMember(email, tripId);
        if (!userId.equals(memberId)) {
            access.requireOwner(email, tripId);
        }
        TripMember member = members.findByTripIdAndUserId(tripId, memberId)
                .orElseThrow(() -> new TripNotFoundException("Member not found"));
        if (member.getRole() == TripRole.OWNER) {
            throw new ConflictException("The owner cannot leave the trip. Delete it instead.");
        }
        members.delete(member);
        jdbc.sql("""
                DELETE x FROM trip_travellers x JOIN travellers t ON t.id = x.traveller_id
                WHERE x.trip_id = ? AND t.user_id = ?""").params(tripId, memberId).update();
        jdbc.sql("DELETE FROM trip_files WHERE trip_id = ? AND user_id = ?").params(tripId, memberId).update();
        if (!userId.equals(memberId)) {
            // Otherwise an old link would let the removed person straight back in.
            jdbc.sql("DELETE FROM trip_invitations WHERE trip_id = ?").param(tripId).update();
        }
    }

    @Transactional
    public void updateWishes(String email, Long tripId, String preferences, BigDecimal personalBudget) {
        Long userId = access.requireMember(email, tripId);
        TripMember member = members.findByTripIdAndUserId(tripId, userId).orElseThrow();
        member.setPreferences(preferences);
        member.setPersonalBudget(personalBudget);
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
