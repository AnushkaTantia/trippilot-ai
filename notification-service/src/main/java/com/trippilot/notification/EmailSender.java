package com.trippilot.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.trippilot.notification.NotificationStore.Email;

/** Sends emails separately from reading events, so a broken mail server never holds up Kafka. */
@Component
class EmailSender {

    private static final Logger log = LoggerFactory.getLogger(EmailSender.class);

    private final NotificationStore store;
    private final JavaMailSender mail;
    private final String from;

    EmailSender(NotificationStore store, JavaMailSender mail, @Value("${notification.email.from}") String from) {
        this.store = store;
        this.mail = mail;
        this.from = from;
    }

    @Scheduled(fixedDelayString = "${notification.email.poll-interval}")
    void sendDueEmails() {
        for (Email email : store.dueEmails()) {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(email.recipient());
            if (email.replyTo() != null) {
                message.setReplyTo(email.replyTo());
            }
            message.setSubject(email.title());
            message.setText(email.message() + "\n\nTripPilot");
            try {
                mail.send(message);
                store.emailSent(email.id());
            } catch (MailException e) {
                log.warn("Email {} was not sent: {}", email.id(), e.getClass().getSimpleName());
                store.emailFailed(email);
            }
        }
    }
}
