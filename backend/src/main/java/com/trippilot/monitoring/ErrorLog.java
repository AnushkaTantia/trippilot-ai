package com.trippilot.monitoring;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionException;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxy;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.AppenderBase;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

/**
 * Collects the mistakes of the software: everything that the server logs as an error, and what browsers report. The
 * same mistake is counted and not listed again. Addresses and secrets are taken out before anything is stored.
 */
@Component
public class ErrorLog {

    private static final String SERVER = "SERVER";
    private static final String BROWSER = "BROWSER";
    /** Strangers can send us anything as a mistake in their browser, so there is a limit to different ones. */
    private static final int MOST_BROWSER_ERRORS = 200;
    private static final int WAITING = 200;
    private static final int KEPT_DAYS = 90;
    private static final String OWN_CODE = "com.trippilot.";

    private static final Pattern EMAIL = Pattern.compile("[^\\s'\"<>(),;:]+@[^\\s'\"<>(),;:/]+\\.[a-zA-Z]+");
    /** Login tokens, invitations and keys: long, with at least one digit */
    private static final Pattern SECRET = Pattern.compile("(?=[A-Za-z_-]*\\d)[A-Za-z0-9_-]{24,}");
    private static final Pattern LONG_NUMBER = Pattern.compile("\\d{7,}");
    /** The compiler numbers them, so they change with every version. */
    private static final Pattern LAMBDA = Pattern.compile("lambda\\$(\\w+)\\$\\d+");
    private static final Pattern BROWSER_TYPE = Pattern.compile("^(?:Uncaught )?(\\w*(?:Error|Exception))\\b");
    /** "at render (https://trips.example.com/assets/index-B3xY_9aQ.js:12:3456)" gives "index" */
    private static final Pattern BROWSER_FILE = Pattern.compile("/([\\w.]+?)(?:-[\\w-]{8})?\\.js");

    private static final org.slf4j.Logger log = LoggerFactory.getLogger(ErrorLog.class);

    /** @param sameness two mistakes with the same text here are the same mistake */
    private record Mistake(String source, String type, String place, String message, String stack, String requestId,
            String sameness) { }

    private final JdbcClient jdbc;
    private final Clock clock;
    private final BlockingQueue<Mistake> waiting = new ArrayBlockingQueue<>(WAITING);
    private final Collector collector = new Collector();

    ErrorLog(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** Hears every line that is logged as an error, wherever it comes from. */
    private final class Collector extends AppenderBase<ILoggingEvent> {

        @Override
        protected void append(ILoggingEvent event) {
            if (event.getLevel().isGreaterOrEqual(Level.ERROR)) {
                // When too many wait, the others are still in the log file.
                waiting.offer(describe(event));
            }
        }
    }

    @PostConstruct
    void listen() {
        Logger root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        collector.setContext(root.getLoggerContext());
        collector.start();
        root.addAppender(collector);
    }

    @PreDestroy
    void stopListening() {
        ((Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME)).detachAppender(collector);
        collector.stop();
    }

    private static Mistake describe(ILoggingEvent event) {
        String requestId = event.getMDCPropertyMap().get("requestId");
        if (!(event.getThrowableProxy() instanceof ThrowableProxy proxy)) {
            String logger = event.getLoggerName();
            return new Mistake(SERVER, logger.substring(logger.lastIndexOf('.') + 1), logger,
                    event.getFormattedMessage(), "", requestId, logger + event.getMessage());
        }
        Throwable error = proxy.getThrowable();
        Throwable cause = error;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        StackTraceElement[] steps = error.getStackTrace();
        StackTraceElement step = Arrays.stream(steps).filter(one -> one.getClassName().startsWith(OWN_CODE))
                .findFirst().orElse(steps.length == 0 ? null : steps[0]);
        String place = step == null ? event.getLoggerName() : LAMBDA.matcher(
                step.getClassName().substring(step.getClassName().lastIndexOf('.') + 1) + "." + step.getMethodName())
                .replaceAll("$1");
        return new Mistake(SERVER, error.getClass().getSimpleName(),
                step == null ? place : place + ", line " + step.getLineNumber(),
                cause.getMessage() == null ? event.getFormattedMessage() : cause.getMessage(),
                ThrowableProxyUtil.asString(proxy), requestId,
                // Without the line, which changes with every version.
                error.getClass().getName() + cause.getClass().getName() + place);
    }

    /** A mistake in somebody's browser. */
    public void browser(String message, String stack, String page) {
        Matcher type = BROWSER_TYPE.matcher(message);
        Matcher file = BROWSER_FILE.matcher(stack);
        waiting.offer(new Mistake(BROWSER, type.find() ? type.group(1) : "Error", page, message, stack,
                MDC.get("requestId"), message + (file.find() ? file.group(1) : "")));
    }

    static String withoutSecrets(String text) {
        String result = EMAIL.matcher(text).replaceAll("(address)");
        result = SECRET.matcher(result).replaceAll("(secret)");
        return LONG_NUMBER.matcher(result).replaceAll("(number)");
    }

    /** Apart from the request, so that a slow database does not hold anybody up. */
    @Scheduled(fixedDelayString = "PT5S")
    public void store() {
        Mistake mistake;
        while ((mistake = waiting.poll()) != null) {
            try {
                store(mistake);
            } catch (DataAccessException | TransactionException e) {
                // Not as an error, which would come straight back here.
                log.warn("A mistake was not stored: {}", e.getMessage());
                return;
            }
        }
    }

    private void store(Mistake mistake) {
        // Numbers are often ids: "Trip 17" and "Trip 18" are the same mistake.
        String fingerprint = hash(mistake.source()
                + withoutSecrets(mistake.sameness()).replaceAll("\\d+", "0"));
        if (mistake.source().equals(BROWSER) && isFull(fingerprint)) {
            return;
        }
        jdbc.sql("""
                INSERT INTO app_errors (fingerprint, source, type, place, message, stack, request_id,
                    first_seen_at, last_seen_at, noticed_at)
                VALUES (:fingerprint, :source, :type, :place, :message, :stack, :requestId, :now, :now, :now)
                ON DUPLICATE KEY UPDATE times = times + 1, last_seen_at = :now, type = :type, place = :place,
                    message = :message, stack = :stack, request_id = :requestId,
                    noticed_at = IF(solved_at IS NULL, noticed_at, :now), solved_at = NULL""")
                .param("fingerprint", fingerprint)
                .param("source", mistake.source())
                .param("type", clean(mistake.type(), 150))
                .param("place", clean(mistake.place(), 250))
                .param("message", clean(mistake.message(), 500))
                .param("stack", clean(mistake.stack(), 6000))
                .param("requestId", mistake.requestId())
                .param("now", now()).update();
    }

    private boolean isFull(String fingerprint) {
        return jdbc.sql("""
                SELECT COUNT(*) >= ? AND COALESCE(SUM(fingerprint = ?), 0) = 0 FROM app_errors
                WHERE source = 'BROWSER'""").params(MOST_BROWSER_ERRORS, fingerprint).query(Boolean.class).single();
    }

    @Scheduled(fixedDelayString = "PT12H", initialDelayString = "PT4M")
    public void deleteOld() {
        jdbc.sql("DELETE FROM app_errors WHERE last_seen_at < ?").param(now().minusDays(KEPT_DAYS)).update();
    }

    private static String clean(String text, int length) {
        String result = withoutSecrets(text);
        return result.length() <= length ? result : result.substring(0, length);
    }

    private static String hash(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
