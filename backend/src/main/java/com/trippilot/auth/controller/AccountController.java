package com.trippilot.auth.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.auth.dto.AuthRequests;
import com.trippilot.auth.service.AccountService;
import com.trippilot.auth.service.JwtService;

import jakarta.validation.Valid;

/** Limited like signing in, because these calls check passwords and codes. */
@RestController
@RequestMapping("/api/v1/auth/account")
@ResponseStatus(HttpStatus.NO_CONTENT)
class AccountController {

    private final AccountService account;

    AccountController(AccountService account) {
        this.account = account;
    }

    @PostMapping("/password")
    void changePassword(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AuthRequests.ChangePassword request) {
        account.changePassword(jwt.getSubject(), JwtService.sessionId(jwt), request);
    }

    @PostMapping("/email")
    void askForEmail(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AuthRequests.ChangeEmail request) {
        account.askForEmail(jwt.getSubject(), request);
    }

    @PostMapping("/email/confirm")
    void confirmEmail(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AuthRequests.EmailCode request) {
        account.confirmEmail(jwt.getSubject(), request.code());
    }

    @PostMapping("/delete")
    void delete(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AuthRequests.DeleteAccount request) {
        account.delete(jwt.getSubject(), request.password());
    }
}
