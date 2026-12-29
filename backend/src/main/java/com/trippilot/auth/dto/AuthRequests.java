package com.trippilot.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** What people send to register, sign in and choose a new password. */
public final class AuthRequests {

    private static final String PASSWORD_RULE = "Password must be between 8 and 72 characters";

    private AuthRequests() {
    }

    /** @param policiesVersion the terms and the privacy policy that were on the screen, and that the person agrees to */
    public record Register(
            @NotBlank(message = "Email is required")
            @Email(message = "Please provide a valid email address")
            @Size(max = 255, message = "Email must not exceed 255 characters") String email,
            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 72, message = PASSWORD_RULE) String password,
            @NotBlank(message = "First name is required")
            @Size(max = 100, message = "First name must not exceed 100 characters") String firstName,
            @Size(max = 100, message = "Last name must not exceed 100 characters") String lastName,
            @NotBlank(message = "Please agree to the terms and the privacy policy") String policiesVersion) { }

    /** @param remember true to stay signed in after the browser is closed */
    public record Confirm(@NotBlank(message = "Please type the code from the email") String code,
            Boolean remember) { }

    /** @param remember true to stay signed in after the browser is closed */
    public record Login(
            @NotBlank(message = "Email is required")
            @Email(message = "Please provide a valid email") String email,
            @NotBlank(message = "Password is required") String password,
            Boolean remember) { }

    public record ForgotPassword(
            @NotBlank(message = "Email is required")
            @Email(message = "Please provide a valid email") String email) { }

    public record ChangePassword(
            @NotBlank(message = "Please type the password that you use now") String current,
            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 72, message = PASSWORD_RULE) String password) { }

    public record ChangeEmail(
            @NotBlank(message = "Email is required")
            @Email(message = "Please provide a valid email address")
            @Size(max = 255, message = "Email must not exceed 255 characters") String email,
            @NotBlank(message = "Please type your password") String password) { }

    public record EmailCode(@NotBlank(message = "Please type the code from the email") String code) { }

    public record DeleteAccount(@NotBlank(message = "Please type your password") String password) { }

    public record NewPassword(@NotBlank(message = "The link is not complete") String token,
            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 72, message = PASSWORD_RULE) String password) { }
}
