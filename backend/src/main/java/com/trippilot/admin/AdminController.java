package com.trippilot.admin;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.support.SupportService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** For those who run TripPilot. SecurityConfig lets nobody else in. */
@RestController
@RequestMapping("/api/v1/admin")
class AdminController {

    record Step(
            @NotBlank(message = "Please write why") @Size(max = 500, message = "Please write at most 500 characters")
            String reason,
            @NotNull(message = "Please type your password") String password) { }

    record PayBack(
            @NotNull(message = "Please type an amount") @DecimalMin(value = "1", message = "The smallest amount is ₹1")
            @Digits(integer = 10, fraction = 2, message = "This amount does not look right") BigDecimal amount,
            @NotBlank(message = "Please write why") @Size(max = 500, message = "Please write at most 500 characters")
            String reason,
            @NotNull(message = "Please type your password") String password) { }

    record Answer(@NotBlank(message = "Please write an answer")
            @Size(max = 2000, message = "Please write at most 2,000 characters") String text) { }

    private final AdminOverview overview;
    private final AdminSearch search;
    private final AdminActions actions;
    private final SupportService support;

    AdminController(AdminOverview overview, AdminSearch search, AdminActions actions, SupportService support) {
        this.overview = overview;
        this.search = search;
        this.actions = actions;
        this.support = support;
    }

    @GetMapping("/overview")
    AdminOverview.Overview overview() {
        return overview.overview();
    }

    @GetMapping("/problems")
    AdminOverview.Problems problems() {
        return overview.problems();
    }

    @PostMapping("/mistakes/{id}/solved")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void solved(@PathVariable Long id) {
        overview.solved(id);
    }

    /** What to look for is sent in the body, because addresses would end up in log files with names in them. */
    @PostMapping("/search")
    AdminSearch.Found search(@RequestBody Words words) {
        return search.find(words.text() == null ? "" : words.text());
    }

    record Words(String text) { }

    @GetMapping("/people/{id}")
    AdminSearch.Person person(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        AdminSearch.Person person = search.person(id);
        actions.looked(jwt.getSubject(), id);
        return person;
    }

    @PostMapping("/people/{id}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void block(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @Valid @RequestBody Step step) {
        actions.block(jwt.getSubject(), id, step.reason(), step.password());
    }

    @PostMapping("/people/{id}/unblock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unblock(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @Valid @RequestBody Step step) {
        actions.unblock(jwt.getSubject(), id, step.reason(), step.password());
    }

    @PostMapping("/people/{id}/sign-out")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void signOut(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @Valid @RequestBody Step step) {
        actions.signOut(jwt.getSubject(), id, step.reason(), step.password());
    }

    @GetMapping("/payments/{id}")
    AdminSearch.Payment payment(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        AdminSearch.Payment payment = search.payment(id);
        actions.looked(jwt.getSubject(), payment.details().personId());
        return payment;
    }

    @PostMapping("/payments/{id}/pay-back")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void payBack(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @Valid @RequestBody PayBack request) {
        actions.payBack(jwt.getSubject(), id, request.amount(), request.reason(), request.password());
    }

    @PostMapping("/payments/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @Valid @RequestBody Step step) {
        actions.cancel(jwt.getSubject(), id, step.reason(), step.password());
    }

    @GetMapping("/messages")
    List<SupportService.Received> messages() {
        return support.messages();
    }

    @PostMapping("/messages/{reference}/answer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void answer(@PathVariable String reference, @Valid @RequestBody Answer answer) {
        support.answer(reference, answer.text());
    }

    @PostMapping("/messages/{reference}/close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void close(@PathVariable String reference) {
        support.close(reference);
    }
}
