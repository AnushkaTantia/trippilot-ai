package com.trippilot.support;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.monitoring.ErrorLog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** For everyone, also without an account. */
@RestController
@RequestMapping("/api/v1/support")
class SupportController {

    /** Line breaks in a name could add lines to the head of an email. */
    record Message(
            @NotNull(message = "Please choose what it is about") SupportService.Topic topic,
            @NotBlank(message = "Please type your name") @Size(max = 100, message = "This name is too long")
            @Pattern(regexp = "\\P{Cntrl}*", message = "Please type your name in one line") String name,
            @NotBlank(message = "Please type your email address")
            @Email(message = "This email address does not look right")
            @Size(max = 255, message = "This email address is too long") String email,
            @NotBlank(message = "Please write a message")
            @Size(max = 2000, message = "Please write at most 2,000 characters") String message) { }

    record Received(String reference) { }

    /** A mistake in the website, which the browser reports by itself. It holds nothing about the person. */
    record BrowserError(@NotBlank @Size(max = 500) String message, @NotNull @Size(max = 4000) String stack,
            @NotNull @Size(max = 200) String page) { }

    private final SupportService support;
    private final ErrorLog errors;

    SupportController(SupportService support, ErrorLog errors) {
        this.support = support;
        this.errors = errors;
    }

    @GetMapping
    SupportService.Operator operator() {
        return support.operator();
    }

    @PostMapping("/errors")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void report(@Valid @RequestBody BrowserError error) {
        errors.browser(error.message(), error.stack(), error.page());
    }

    @PostMapping("/messages")
    @ResponseStatus(HttpStatus.CREATED)
    Received send(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Message message) {
        return new Received(support.send(jwt == null ? null : jwt.getSubject(), message));
    }
}
