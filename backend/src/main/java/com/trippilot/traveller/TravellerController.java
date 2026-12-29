package com.trippilot.traveller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.traveller.Traveller.Berth;
import com.trippilot.traveller.Traveller.Gender;
import com.trippilot.traveller.Traveller.Meal;
import com.trippilot.traveller.Traveller.Seat;
import com.trippilot.traveller.TravellerService.TripTravellers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1")
class TravellerController {

    /** @param allowed the person, or the parent of a child, agrees that their details are saved */
    record TravellerRequest(@NotBlank @Size(max = 100) String name, @NotNull LocalDate birthDate,
            @NotNull Gender gender, Berth berth, Seat seat, Meal meal, @NotNull @AssertTrue Boolean allowed) {

        private Traveller traveller() {
            return new Traveller(null, name, birthDate, gender, berth, seat, meal);
        }
    }

    record Added(Long id) { }

    private final TravellerService travellers;

    TravellerController(TravellerService travellers) {
        this.travellers = travellers;
    }

    @GetMapping("/users/me/travellers")
    List<Traveller> list(@AuthenticationPrincipal Jwt jwt) {
        return travellers.list(jwt.getSubject());
    }

    @PostMapping("/users/me/travellers")
    @ResponseStatus(HttpStatus.CREATED)
    Added add(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TravellerRequest request) {
        return new Added(travellers.add(jwt.getSubject(), request.traveller()));
    }

    @PutMapping("/users/me/travellers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void change(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @Valid @RequestBody TravellerRequest request) {
        travellers.change(jwt.getSubject(), id, request.traveller());
    }

    @DeleteMapping("/users/me/travellers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        travellers.delete(jwt.getSubject(), id);
    }

    @GetMapping("/trips/{tripId}/travellers")
    TripTravellers onTrip(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId) {
        return travellers.onTrip(jwt.getSubject(), tripId);
    }

    @PutMapping("/trips/{tripId}/travellers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void addToTrip(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId, @PathVariable Long id) {
        travellers.addToTrip(jwt.getSubject(), tripId, id);
    }

    @DeleteMapping("/trips/{tripId}/travellers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeFromTrip(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId, @PathVariable Long id) {
        travellers.removeFromTrip(jwt.getSubject(), tripId, id);
    }
}
