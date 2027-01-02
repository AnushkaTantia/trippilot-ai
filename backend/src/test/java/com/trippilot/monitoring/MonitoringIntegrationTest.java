package com.trippilot.monitoring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.trippilot.integration.MySqlTest;

class MonitoringIntegrationTest extends MySqlTest {

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private ErrorLog errors;

    @Autowired
    private Alarms alarms;

    @Autowired
    private Traffic traffic;

    @BeforeEach
    void nothingIsWrong() {
        errors.store();
        for (String table : new String[] {"app_errors", "alarms", "request_counts"}) {
            jdbc.sql("DELETE FROM " + table).update();
        }
    }

    // ---------------- Mistakes ----------------

    @Test
    void theSameMistakeIsCountedAndComesBackWhenItWasNotSolved() {
        for (int trip = 1; trip <= 3; trip++) {
            LoggerFactory.getLogger("test").error("It failed", failure("Trip " + trip + " of asha@example.com"));
        }
        errors.store();
        assertThat(count("app_errors WHERE times = 3 AND type = 'IllegalStateException' AND source = 'SERVER'")).isOne();
        assertThat(jdbc.sql("SELECT CONCAT(message, stack) FROM app_errors").query(String.class).single())
                .contains("Trip 3 of (address)").contains("failure").doesNotContain("asha");

        jdbc.sql("UPDATE app_errors SET solved_at = '2026-12-01', noticed_at = '2026-11-01'").update();
        LoggerFactory.getLogger("test").error("It failed", failure("Trip 4"));
        errors.store();
        assertThat(count("app_errors WHERE solved_at IS NULL AND noticed_at = '2027-01-01 04:00:00'")).isOne();
    }

    private static IllegalStateException failure(String message) {
        return new IllegalStateException(message);
    }

    @Test
    void browsersReportMistakesButCannotFillTheDatabase() throws Exception {
        String report = """
                {"message":"TypeError: x is undefined","page":"/trips/…","stack":"at y (https://t.example/assets/%s:1:2)"}""";
        for (String file : new String[] {"index-aaaaaaaa.js", "index-bbbbbbbb.js"}) {
            mvc.perform(json(post("/api/v1/support/errors"), report.formatted(file))).andExpect(status().isNoContent());
        }
        errors.store();
        assertThat(count("app_errors WHERE source = 'BROWSER' AND type = 'TypeError' AND times = 2"))
                .as("a new version of the same file").isOne();

        for (int i = 0; i < 205; i++) {
            jdbc.sql("""
                    INSERT INTO app_errors (fingerprint, source, type, place, message, stack, first_seen_at,
                        last_seen_at, noticed_at) VALUES (?, 'BROWSER', '', '', '', '', '2027-01-01', '2027-01-01',
                        '2027-01-01')""").param("f" + i).update();
        }
        errors.browser("Something else", "", "/");
        errors.browser("TypeError: x is undefined", "at y (/assets/index-cccccccc.js:1:2)", "/");
        errors.store();
        assertThat(count("app_errors WHERE message = 'Something else'")).isZero();
        assertThat(count("app_errors WHERE times = 3")).isOne();
    }

    // ---------------- Numbers ----------------

    @Test
    void requestsAreCountedExceptThoseOfMachines() throws Exception {
        traffic.store();
        jdbc.sql("DELETE FROM request_counts").update();
        mvc.perform(get("/api/v1/support"));
        mvc.perform(get("/api/v1/status"));
        mvc.perform(get("/api/v1/admin/overview").with(admin()));
        traffic.store();
        mvc.perform(get("/api/v1/support"));
        traffic.store();
        assertThat(count("request_counts WHERE requests = 2 AND errors = 0 AND started_at = '2027-01-01 04:00:00'"))
                .isOne();
    }

    // ---------------- Alarms ----------------

    @Test
    void anAlarmSendsOneEmailWhenItStartsAndOneWhenItIsOver() {
        int before = emails("Alarm");
        int over = emails("AlarmOver");
        alarms.look();
        assertThat(count("alarms")).isZero();

        requests(1000, 4);
        alarms.look();
        assertThat(count("alarms")).as("a few failures among many requests").isZero();

        requests(100, 10);
        alarms.look();
        alarms.look();
        assertThat(count("alarms WHERE name = 'MANY_ERRORS' AND ended_at IS NULL")).isOne();
        assertThat(emails("Alarm")).isEqualTo(before + 1);
        assertThat(emailed(OPERATOR, "title")).isEqualTo("Many requests fail");

        requests(100, 0);
        alarms.look();
        assertThat(count("alarms WHERE ended_at IS NOT NULL")).isOne();
        assertThat(emails("AlarmOver")).isEqualTo(over + 1);

        // It comes and goes: no second email within the hour.
        requests(100, 10);
        alarms.look();
        assertThat(count("alarms WHERE ended_at IS NULL")).isOne();
        assertThat(emails("Alarm")).isEqualTo(before + 1);

        requests(100, 0);
        alarms.look();
        jdbc.sql("UPDATE alarms SET told_at = '2026-12-31'").update();
        requests(100, 10);
        alarms.look();
        assertThat(emails("Alarm")).isEqualTo(before + 2);
    }

    @Test
    void newMistakesAndLongWaitsRaiseAnAlarm() {
        LoggerFactory.getLogger("test").error("It failed", failure("Oh"));
        errors.store();
        jdbc.sql("""
                INSERT INTO contact_messages (reference, name, email, topic, message, created_at)
                VALUES ('TP-OLDEST1', 'Asha', 'a@example.com', 'COMPLAINT', 'Hello?', '2026-12-05')""").update();
        alarms.look();
        jdbc.sql("DELETE FROM contact_messages WHERE reference = 'TP-OLDEST1'").update();
        assertThat(jdbc.sql("SELECT name FROM alarms WHERE ended_at IS NULL").query(String.class).list())
                .contains("NEW_MISTAKE", "MESSAGES_WAIT").doesNotContain("MANY_ERRORS", "SLOW");

        int over = emails("AlarmOver");
        jdbc.sql("DELETE FROM app_errors").update();
        alarms.look();
        assertThat(emails("AlarmOver")).as("only the message: an old mistake may still be there").isEqualTo(over + 1);
    }

    @Test
    void theStatusPageFailsWhenNoEmailCouldTellAboutIt() throws Exception {
        mvc.perform(get("/api/v1/status")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("OK"));
        jdbc.sql("""
                INSERT INTO alarms (name, title, text, started_at)
                VALUES ('EMAILS_WAIT', 'No emails go out', 'Secret', '2027-01-01')""").update();
        mvc.perform(get("/api/v1/status")).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$.status").value("PROBLEM"));
    }

    private void requests(int all, int failed) {
        jdbc.sql("DELETE FROM request_counts").update();
        jdbc.sql("INSERT INTO request_counts VALUES ('2027-01-01 03:55:00', ?, ?, 0, 0)").params(all, failed).update();
    }

    private int count(String from) {
        return jdbc.sql("SELECT COUNT(*) FROM " + from).query(Integer.class).single();
    }

    private int emails(String type) {
        return jdbc.sql("SELECT COUNT(*) FROM outbox_events WHERE payload ->> '$.type' = ?").param(type)
                .query(Integer.class).single();
    }
}
