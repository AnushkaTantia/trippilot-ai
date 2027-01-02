package com.trippilot.user.service;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Who may open the admin area. This is a setting of the server and not a value in the database, so nobody can make
 * themselves an admin through the website. An address counts only once its owner has an account, which needs the code
 * from that mailbox.
 */
@Component
public class Admins {

    public static final String ROLE = "ADMIN";

    private final Set<String> emails;

    Admins(@Value("${trippilot.admin-emails}") List<String> emails) {
        this.emails = emails.stream().map(email -> email.trim().toLowerCase(Locale.ROOT))
                .filter(email -> !email.isEmpty()).collect(Collectors.toUnmodifiableSet());
    }

    public boolean isAdmin(String email) {
        return emails.contains(email);
    }

    public String roleOf(String email) {
        return isAdmin(email) ? ROLE : "USER";
    }
}
