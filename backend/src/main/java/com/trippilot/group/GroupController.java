package com.trippilot.group;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.group.DiscussionService.Comment;
import com.trippilot.group.DiscussionService.Votes;
import com.trippilot.group.ExpenseService.Expenses;
import com.trippilot.group.MemberService.Invitation;
import com.trippilot.group.MemberService.Member;
import com.trippilot.trip.entity.TripRole;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1")
class GroupController {

    record InvitationRequest(@NotNull TripRole role) { }

    record WishesRequest(@Size(max = 500) String preferences,
            @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal personalBudget) { }

    record CommentRequest(@NotBlank @Size(max = 1000) String text) { }

    record VoteRequest(@Min(-1) @Max(1) int value) { }

    record ExpenseRequest(@NotBlank @Size(max = 150) String title,
            @NotNull @DecimalMin("0.01") @DecimalMax("10000000") @Digits(integer = 10, fraction = 2) BigDecimal amount,
            @Size(max = 50) List<@NotNull Long> sharedBy) { }

    record EarlierCostsRequest(@NotNull @Size(max = 500) List<@NotNull Long> shared) { }

    private final MemberService members;
    private final DiscussionService discussion;
    private final ExpenseService expenses;

    GroupController(MemberService members, DiscussionService discussion, ExpenseService expenses) {
        this.members = members;
        this.discussion = discussion;
        this.expenses = expenses;
    }

    @GetMapping("/trips/{tripId}/members")
    List<Member> members(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId) {
        return members.list(jwt.getSubject(), tripId);
    }

    @PutMapping("/trips/{tripId}/members/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void updateWishes(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId,
            @Valid @RequestBody WishesRequest request) {
        members.updateWishes(jwt.getSubject(), tripId, request.preferences(), request.personalBudget());
    }

    @DeleteMapping("/trips/{tripId}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeMember(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId, @PathVariable Long userId) {
        members.remove(jwt.getSubject(), tripId, userId);
    }

    @PostMapping("/trips/{tripId}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, String> invite(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId,
            @Valid @RequestBody InvitationRequest request) {
        return Map.of("token", members.invite(jwt.getSubject(), tripId, request.role()));
    }

    @GetMapping("/invitations/{token}")
    Invitation invitation(@PathVariable String token) {
        return members.invitation(token);
    }

    @PostMapping("/invitations/{token}/accept")
    Map<String, Long> join(@AuthenticationPrincipal Jwt jwt, @PathVariable String token) {
        return Map.of("tripId", members.join(jwt.getSubject(), token));
    }

    @GetMapping("/trips/{tripId}/comments")
    List<Comment> comments(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId) {
        return discussion.comments(jwt.getSubject(), tripId);
    }

    @PostMapping("/trips/{tripId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    void comment(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId,
            @Valid @RequestBody CommentRequest request) {
        discussion.comment(jwt.getSubject(), tripId, request.text());
    }

    @GetMapping("/trips/{tripId}/votes")
    List<Votes> votes(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId) {
        return discussion.votes(jwt.getSubject(), tripId);
    }

    @PutMapping("/trips/{tripId}/items/{itemId}/vote")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void vote(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId, @PathVariable Long itemId,
            @Valid @RequestBody VoteRequest request) {
        discussion.vote(jwt.getSubject(), tripId, itemId, request.value());
    }

    @GetMapping("/trips/{tripId}/expenses")
    Expenses expenses(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId) {
        return expenses.list(jwt.getSubject(), tripId);
    }

    @PostMapping("/trips/{tripId}/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    void addExpense(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId,
            @Valid @RequestBody ExpenseRequest request) {
        expenses.add(jwt.getSubject(), tripId, request.title(), request.amount(), request.sharedBy());
    }

    /** People who joined when there were costs already, for those who can decide about sharing them */
    @GetMapping("/trips/{tripId}/newcomers")
    List<ExpenseService.Newcomer> newcomers(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId) {
        return expenses.newcomers(jwt.getSubject(), tripId);
    }

    @PutMapping("/trips/{tripId}/newcomers/{userId}/earlier-costs")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void shareEarlierCosts(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId, @PathVariable Long userId,
            @Valid @RequestBody EarlierCostsRequest request) {
        expenses.shareEarlier(jwt.getSubject(), tripId, userId, request.shared());
    }

    @DeleteMapping("/trips/{tripId}/expenses/{expenseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteExpense(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId, @PathVariable Long expenseId) {
        expenses.delete(jwt.getSubject(), tripId, expenseId);
    }
}
