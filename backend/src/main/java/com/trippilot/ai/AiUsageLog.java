package com.trippilot.ai;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.trippilot.common.exception.ConflictException;

/** Records what every AI call and tool call used, and enforces the daily limit per user. */
@Component
public class AiUsageLog {

    private static final int MAX_LOGGED_ARGUMENTS = 2_000;

    private final JdbcClient jdbc;
    private final Clock clock;
    private final long dailyTokenLimit;

    public AiUsageLog(JdbcClient jdbc, Clock clock,
            @Value("${trippilot.ai.daily-token-limit}") long dailyTokenLimit) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.dailyTokenLimit = dailyTokenLimit;
    }

    public void requireBudget(Long userId) {
        Long used = jdbc.sql("""
                SELECT COALESCE(SUM(input_tokens + output_tokens), 0) FROM ai_usage
                WHERE user_id = ? AND created_at >= ?
                """)
                .params(userId, LocalDate.now(clock.withZone(ZoneOffset.UTC)).atStartOfDay())
                .query(Long.class).single();
        if (used >= dailyTokenLimit) {
            throw new ConflictException(
                    "You have reached today's AI limit. You can still plan with the form, or come back tomorrow.");
        }
    }

    public void recordModelCall(Long userId, Long sessionId, String model, ChatResponse response) {
        Usage usage = response.getMetadata().getUsage();
        int inputTokens = usage == null || usage.getPromptTokens() == null ? 0 : usage.getPromptTokens();
        int outputTokens = usage == null || usage.getCompletionTokens() == null ? 0 : usage.getCompletionTokens();
        jdbc.sql("""
                INSERT INTO ai_usage (user_id, session_id, model, input_tokens, output_tokens)
                VALUES (?, ?, ?, ?, ?)
                """)
                .params(userId, sessionId, model, inputTokens, outputTokens).update();
    }

    public void recordToolCall(Long sessionId, String tool, String arguments, boolean succeeded, long millis) {
        String stored = arguments != null && arguments.length() > MAX_LOGGED_ARGUMENTS
                ? arguments.substring(0, MAX_LOGGED_ARGUMENTS) : arguments;
        jdbc.sql("""
                INSERT INTO ai_tool_calls (session_id, tool, arguments, succeeded, duration_ms)
                VALUES (?, ?, ?, ?, ?)
                """)
                .params(sessionId, tool, stored, succeeded, (int) millis).update();
    }
}
