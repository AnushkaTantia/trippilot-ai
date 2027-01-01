package com.trippilot.papers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.trippilot.integration.MySqlTest;

class TripFileIntegrationTest extends MySqlTest {

    private static final byte[] TICKET = "%PDF-1.7 PNR 4512345678".getBytes(StandardCharsets.UTF_8);
    private static final byte[] PHOTO = {(byte) 0xff, (byte) 0xd8, (byte) 0xff, (byte) 0xe0, 1, 2, 3};

    @Autowired
    private JdbcClient jdbc;

    private String owner;
    private int trip;

    @BeforeEach
    void planATrip() throws Exception {
        owner = register();
        trip = approveTrip(owner);
    }

    @Test
    void keepsATicketForEverybodyOnTheTrip() throws Exception {
        String friend = join("VIEWER");
        int file = added(add(owner, "C:\\Users\\me\\Train ticket.PDF", TICKET, null));
        int photo = added(add(friend, "../boarding pass.png", PHOTO, null));

        mvc.perform(get("/api/v1/trips/{id}/files", trip).with(user(friend))).andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name").value("Train ticket.pdf"))
                .andExpect(jsonPath("$[0].size").value(TICKET.length)).andExpect(jsonPath("$[0].mine").value(false))
                .andExpect(jsonPath("$[1].name").value("boarding pass.jpg")).andExpect(jsonPath("$[1].mine").value(true));
        mvc.perform(get("/api/v1/trips/{id}/files/{file}", trip, file).with(user(friend))).andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf")).andExpect(content().bytes(TICKET))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", containsString("no-store")));

        remove(friend, file).andExpect(status().isNotFound());
        remove(owner, photo).andExpect(status().isNoContent());
        remove(owner, file).andExpect(status().isNoContent());
        assertThat(files()).isZero();
    }

    @Test
    void strangersSeeNothing() throws Exception {
        int file = added(add(owner, "ticket.pdf", TICKET, null));
        String stranger = register();
        int own = approveTrip(stranger);

        mvc.perform(get("/api/v1/trips/{id}/files", trip).with(user(stranger))).andExpect(status().isNotFound());
        add(stranger, "ticket.pdf", TICKET, null).andExpect(status().isNotFound());
        remove(stranger, file).andExpect(status().isNotFound());
        // Not over another trip either
        mvc.perform(get("/api/v1/trips/{id}/files/{file}", own, file).with(user(stranger)))
                .andExpect(status().isNotFound());
    }

    @Test
    void refusesOtherKindsAndBigFiles() throws Exception {
        add(owner, "ticket.pdf", "<html><script>alert(1)</script>".getBytes(), null)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(containsString("PDF")));
        add(owner, "empty.pdf", new byte[0], null).andExpect(status().isBadRequest());
        add(owner, "big.pdf", Arrays.copyOf(TICKET, TripFileService.MAX_BYTES + 1), null)
                .andExpect(status().isBadRequest());
        add(owner, "big.pdf", Arrays.copyOf(TICKET, TripFileService.MAX_BYTES), null).andExpect(status().isCreated());
        assertThat(files()).isEqualTo(1);
    }

    @Test
    void aTripHasRoomForFortyFiles() throws Exception {
        for (int i = 0; i < TripFileService.MAX_FILES; i++) {
            add(owner, "ticket.pdf", TICKET, null).andExpect(status().isCreated());
        }
        add(owner, "ticket.pdf", TICKET, null).andExpect(status().isConflict());
    }

    @Test
    void belongsToABookingAndStaysWhenThatIsRemoved() throws Exception {
        int offer = JsonPath.<List<Integer>>read(bookings(), "$.toBook[?(@.type == 'HOTEL')].offerId").getFirst();
        mvc.perform(json(put("/api/v1/trips/{id}/own-bookings/offers/{offer}", trip, offer), "{}").with(user(owner)))
                .andExpect(status().isNoContent());
        Integer booking = JsonPath.<List<Integer>>read(bookings(), "$.toBook[*].booking.id").getFirst();

        added(add(owner, "voucher.pdf", TICKET, booking));
        add(owner, "voucher.pdf", TICKET, booking + 1000).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/trips/{id}/files", trip).with(user(owner)))
                .andExpect(jsonPath("$[0].bookingId").value(booking));

        mvc.perform(delete("/api/v1/trips/{id}/own-bookings/{booking}", trip, booking).with(user(owner)));
        mvc.perform(get("/api/v1/trips/{id}/files", trip).with(user(owner))).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].bookingId").isEmpty());
    }

    @Test
    void goesWithThePersonAndWithTheTrip() throws Exception {
        String friend = join("EDITOR");
        add(friend, "mine.pdf", TICKET, null);
        add(owner, "ours.pdf", TICKET, null);
        mvc.perform(get("/api/v1/users/me/data").with(user(friend)))
                .andExpect(jsonPath("$.ticketsAndPapers", hasSize(1)))
                .andExpect(jsonPath("$.ticketsAndPapers[0].name").value("mine.pdf"));

        long friendId = jdbc.sql("SELECT id FROM users WHERE email = ?").param(friend).query(Long.class).single();
        mvc.perform(delete("/api/v1/trips/{id}/members/{user}", trip, friendId).with(user(friend)))
                .andExpect(status().isNoContent());
        assertThat(files()).isEqualTo(1);

        mvc.perform(delete("/api/v1/trips/{id}", trip).with(user(owner))).andExpect(status().isNoContent());
        assertThat(files()).isZero();
    }

    @Test
    void goesWithTheAccountEvenIfTheTripStays() throws Exception {
        join("EDITOR");
        add(owner, "mine.pdf", TICKET, null);
        mvc.perform(json(post("/api/v1/auth/account/delete"), "{\"password\":\"TestPassword123!\"}")
                .with(user(owner))).andExpect(status().is2xxSuccessful());
        assertThat(jdbc.sql("SELECT COUNT(*) FROM trips WHERE id = ?").param(trip).query(Long.class).single()).isOne();
        assertThat(files()).isZero();
    }

    private String join(String role) throws Exception {
        String friend = register();
        String invitation = JsonPath.read(body(mvc.perform(json(post("/api/v1/trips/{id}/invitations", trip),
                "{\"role\":\"%s\"}".formatted(role)).with(user(owner)))), "$.token");
        mvc.perform(post("/api/v1/invitations/{token}/accept", invitation).with(user(friend)))
                .andExpect(status().isOk());
        return friend;
    }

    private ResultActions add(String who, String name, byte[] content, Integer booking) throws Exception {
        var request = multipart("/api/v1/trips/{id}/files", trip)
                .file(new MockMultipartFile("file", name, "application/octet-stream", content));
        if (booking != null) {
            request.param("bookingId", booking.toString());
        }
        return mvc.perform(request.with(user(who)));
    }

    private static int added(ResultActions result) throws Exception {
        return JsonPath.read(body(result.andExpect(status().isCreated())), "$.id");
    }

    private ResultActions remove(String who, int file) throws Exception {
        return mvc.perform(delete("/api/v1/trips/{id}/files/{file}", trip, file).with(user(who)));
    }

    private String bookings() throws Exception {
        return body(mvc.perform(get("/api/v1/trips/{id}/own-bookings", trip).with(user(owner))));
    }

    private long files() {
        return jdbc.sql("SELECT COUNT(*) FROM trip_files WHERE trip_id = ?").param(trip).query(Long.class).single();
    }
}
