package com.trippilot.planning.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.trippilot.ai.AiUsageLog;
import com.trippilot.ai.PlannerAgent;
import com.trippilot.ai.PlannerEvent;
import com.trippilot.ai.PlannerEvent.Type;
import com.trippilot.common.exception.ConflictException;
import com.trippilot.common.exception.TripNotFoundException;
import com.trippilot.common.provider.ProviderException;
import com.trippilot.itinerary.dto.CreateItineraryDayRequest;
import com.trippilot.itinerary.dto.CreateItineraryItemRequest;
import com.trippilot.itinerary.dto.CreateItineraryWithDaysRequest;
import com.trippilot.itinerary.dto.ItineraryResponse;
import com.trippilot.itinerary.repository.ItineraryItemRepository;
import com.trippilot.itinerary.service.ItineraryService;
import com.trippilot.planning.entity.PlanningMessage;
import com.trippilot.planning.entity.PlanningSession;
import com.trippilot.planning.plan.Choices;
import com.trippilot.planning.plan.PlanAssembler;
import com.trippilot.planning.plan.PlanRequest;
import com.trippilot.planning.plan.PlanStep;
import com.trippilot.planning.plan.TripOptions;
import com.trippilot.planning.plan.TripPlaces;
import com.trippilot.planning.plan.TripPlan;
import com.trippilot.planning.plan.TripPlan.Day;
import com.trippilot.planning.plan.TripPlan.Item;
import com.trippilot.planning.repository.PlanningMessageRepository;
import com.trippilot.planning.repository.PlanningSessionRepository;
import com.trippilot.travel.Offer;
import com.trippilot.travel.TravelOffer;
import com.trippilot.travel.TravelOfferRepository;
import com.trippilot.trip.dto.CreateTripRequest;
import com.trippilot.trip.entity.Trip;
import com.trippilot.trip.repository.TripMemberRepository;
import com.trippilot.trip.repository.TripRepository;
import com.trippilot.trip.service.TripService;
import com.trippilot.user.entity.User;
import com.trippilot.user.service.CurrentUser;
import com.trippilot.user.service.PreferencesService;

import tools.jackson.databind.json.JsonMapper;

/** A planning session is one conversation and the plan it leads to. */
@Service
public class PlanningService {

    public record MessageView(String role, String content) { }

    public record SessionView(Long id, String title, Long tripId, List<MessageView> messages, TripPlan plan) { }

    public record SessionSummary(Long id, String title, Long tripId) { }

    private static final Logger log = LoggerFactory.getLogger(PlanningService.class);
    private static final int MAX_TITLE = 80;
    private static final String APPROVED = "APPROVED";

    private final PlanningSessionRepository sessions;
    private final PlanningMessageRepository messages;
    private final PlannerAgent agent;
    private final AiUsageLog usageLog;
    private final PlanAssembler assembler;
    private final TripService trips;
    private final TripRepository tripRepository;
    private final TripMemberRepository members;
    private final ItineraryService itineraries;
    private final ItineraryItemRepository itineraryItems;
    private final TravelOfferRepository offers;
    private final CurrentUser currentUser;
    private final PreferencesService preferences;
    private final TransactionTemplate transaction;
    private final JsonMapper json;

    /** Sessions the AI is answering right now, so one conversation has one reply at a time. */
    private final Set<Long> busy = ConcurrentHashMap.newKeySet();

    public PlanningService(PlanningSessionRepository sessions, PlanningMessageRepository messages,
            PlannerAgent agent, AiUsageLog usageLog, PlanAssembler assembler, TripService trips,
            TripRepository tripRepository, TripMemberRepository members,
            ItineraryService itineraries, ItineraryItemRepository itineraryItems, TravelOfferRepository offers,
            CurrentUser currentUser, PreferencesService preferences, TransactionTemplate transaction,
            JsonMapper json) {
        this.sessions = sessions;
        this.messages = messages;
        this.agent = agent;
        this.usageLog = usageLog;
        this.assembler = assembler;
        this.trips = trips;
        this.tripRepository = tripRepository;
        this.members = members;
        this.itineraries = itineraries;
        this.itineraryItems = itineraryItems;
        this.offers = offers;
        this.currentUser = currentUser;
        this.preferences = preferences;
        this.transaction = transaction;
        this.json = json;
    }

    public boolean aiEnabled() {
        return agent.isEnabled();
    }

    public SessionSummary start(String email, String firstMessage) {
        PlanningSession session = new PlanningSession();
        session.setUserId(currentUser.require(email).getId());
        session.setInitialMessage(firstMessage.trim());
        return summary(sessions.save(session));
    }

    /** Builds a plan from a filled-in form. No AI involved. */
    public SessionView planFromForm(String email, PlanRequest request, Consumer<PlanStep> progress) {
        currentUser.require(email);
        TripPlan plan = assembler.assemble(request, progress);
        return keep(email, plan.title(), json.writeValueAsString(plan));
    }

    SessionView keep(String email, String title, String plan) {
        PlanningSession session = new PlanningSession();
        session.setUserId(currentUser.require(email).getId());
        session.setInitialMessage(title);
        session.setProposal(plan);
        return view(sessions.save(session));
    }

    public List<SessionSummary> list(String email) {
        return sessions.findTop20ByUserIdOrderByIdDesc(currentUser.require(email).getId())
                .stream().map(this::summary).toList();
    }

    /** What people can choose instead of what is in the plan. */
    public TripOptions options(String email, Long sessionId) {
        PlanningSession session = find(currentUser.require(email), sessionId);
        requireOpen(session);
        return assembler.options(requirePlan(session));
    }

    /** What people can add to their days. */
    public TripPlaces places(String email, Long sessionId) {
        PlanningSession session = find(currentUser.require(email), sessionId);
        requireOpen(session);
        return assembler.places(requirePlan(session));
    }

    /** Plans the same trip again with what somebody chose or changed. */
    public SessionView choose(String email, Long sessionId, Choices choices) {
        User user = currentUser.require(email);
        PlanningSession session = find(user, sessionId);
        requireOpen(session);
        if (!busy.add(sessionId)) {
            throw new ConflictException("TripPilot is still working on this plan. Try again in a moment.");
        }
        try {
            saveProposal(user.getId(), sessionId,
                    assembler.choose(requirePlan(session), choices));
        } finally {
            busy.remove(sessionId);
        }
        return get(email, sessionId);
    }

    private TripPlan requirePlan(PlanningSession session) {
        TripPlan plan = plan(session);
        if (plan == null) {
            throw new ConflictException("There is no plan yet.");
        }
        return plan;
    }

    public SessionView get(String email, Long sessionId) {
        return view(find(currentUser.require(email), sessionId));
    }

    /** Checks everything that should be reported as a normal error before the reply is streamed. */
    public Runnable prepareReply(String email, Long sessionId, String content, Consumer<PlannerEvent> events) {
        if (!agent.isEnabled()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "AI chat is not set up on this server. You can still plan with the form.");
        }
        User user = currentUser.require(email);
        PlanningSession session = find(user, sessionId);
        requireOpen(session);
        usageLog.requireBudget(user.getId());
        if (!busy.add(sessionId)) {
            throw new ConflictException("TripPilot is still answering your last message.");
        }
        return () -> {
            try {
                answer(email, user, sessionId, content.trim(), events);
            } finally {
                busy.remove(sessionId);
            }
        };
    }

    private void answer(String email, User user, Long sessionId, String content, Consumer<PlannerEvent> events) {
        try {
            append(sessionId, PlanningMessage.USER, content);
            PlannerAgent.Context context = new PlannerAgent.Context(user.getId(), sessionId,
                    preferences.get(email), groupWishes(sessionId), messages.findAllBySessionIdOrderBySequenceNumberAsc(sessionId),
                    plan(find(user, sessionId)));
            String reply = agent.reply(context, plan -> saveProposal(user.getId(), sessionId, plan), events);
            append(sessionId, PlanningMessage.ASSISTANT, reply);
            events.accept(new PlannerEvent(Type.MESSAGE, reply));
            events.accept(new PlannerEvent(Type.DONE, ""));
        } catch (ConflictException | ProviderException e) {
            events.accept(new PlannerEvent(Type.ERROR, e.getMessage()));
        } catch (RuntimeException e) {
            log.error("AI planning failed for session {}", sessionId, e);
            events.accept(new PlannerEvent(Type.ERROR,
                    "The AI planner is not available right now. Please try again, or use the form."));
        }
    }

    private List<String> groupWishes(Long sessionId) {
        Long tripId = sessions.findById(sessionId).orElseThrow().getChangesTripId();
        return tripId == null ? List.of() : members.findAllByTripIdOrderByIdAsc(tripId).stream()
                .filter(member -> member.getPreferences() != null || member.getPersonalBudget() != null)
                .map(member -> "%s (personal budget: %s)".formatted(
                        member.getPreferences() == null ? "No wishes given" : member.getPreferences(),
                        member.getPersonalBudget() == null ? "not given" : "₹" + member.getPersonalBudget()))
                .toList();
    }

    private void append(Long sessionId, String role, String content) {
        messages.save(new PlanningMessage(sessionId, messages.countBySessionId(sessionId) + 1, role, content));
    }

    private void saveProposal(Long userId, Long sessionId, TripPlan plan) {
        transaction.executeWithoutResult(status -> {
            PlanningSession session = sessions.findForUpdate(sessionId, userId).orElseThrow();
            requireOpen(session);
            session.setProposal(json.writeValueAsString(plan));
        });
    }

    /** Turns the plan on screen into a trip with an itinerary and bookable offers. */
    public Long approve(String email, Long sessionId) {
        Long userId = currentUser.require(email).getId();
        return transaction.execute(status -> {
            PlanningSession session = sessions.findForUpdate(sessionId, userId)
                    .orElseThrow(() -> new TripNotFoundException("Planning session not found"));
            requireOpen(session);
            TripPlan plan = plan(session);
            if (plan == null) {
                throw new ConflictException("There is no plan to approve yet.");
            }
            Long tripId = session.getChangesTripId() == null
                    ? trips.createTrip(email, tripRequest(plan)).getId()
                    : changeTrip(userId, session.getChangesTripId(), plan);
            saveItinerary(email, tripId, plan);
            session.setTripId(tripId);
            session.setStatus(APPROVED);
            session.setConfirmedAt(LocalDateTime.now(ZoneOffset.UTC));
            return tripId;
        });
    }

    private Long changeTrip(Long userId, Long tripId, TripPlan plan) {
        tripRepository.findEditable(tripId, userId)
                .orElseThrow(() -> new TripNotFoundException("Trip not found"));
        Trip trip = tripRepository.lock(tripId).orElseThrow();
        requireNotBooked(trip);
        trip.setDestination(plan.destination().name());
        trip.setStartDate(plan.request().startDate());
        trip.setEndDate(plan.request().endDate());
        trip.setTravelerCount(plan.request().travelers());
        if (plan.request().budget() != null) {
            trip.setEstimatedBudget(plan.request().budget());
        }
        return tripId;
    }

    /** Starts a conversation about changing a trip, beginning with the plan it has now. */
    public SessionView changeSession(String email, Long tripId) {
        Long userId = currentUser.require(email).getId();
        Trip trip = tripRepository.findEditable(tripId, userId)
                .orElseThrow(() -> new TripNotFoundException("Trip not found"));
        requireNotBooked(trip);
        PlanningSession session = new PlanningSession();
        session.setUserId(userId);
        session.setInitialMessage("Change " + trip.getTitle());
        session.setChangesTripId(tripId);
        sessions.findFirstByTripIdOrderByIdDesc(tripId)
                .ifPresent(previous -> session.setProposal(previous.getProposal()));
        return view(sessions.save(session));
    }

    /** Prices expire after a while, so this builds the same trip again with new ones. */
    public void refreshPrices(String email, Long tripId) {
        Trip trip = tripRepository.findEditable(tripId, currentUser.require(email).getId())
                .orElseThrow(() -> new TripNotFoundException("Trip not found"));
        requireNotBooked(trip);
        TripPlan old = sessions.findFirstByTripIdOrderByIdDesc(tripId).map(this::plan).orElseThrow(() ->
                new ConflictException("This trip was not planned by TripPilot, so it has no prices to refresh."));
        TripPlan fresh = assembler.assemble(old.request());
        transaction.executeWithoutResult(status -> {
            requireNotBooked(tripRepository.lock(tripId).orElseThrow());
            saveItinerary(email, tripId, fresh);
        });
    }

    private static void requireNotBooked(Trip trip) {
        if (Trip.BOOKING.equals(trip.getStatus()) || Trip.BOOKED.equals(trip.getStatus())) {
            throw new ConflictException("This trip is already being booked.");
        }
    }

    private void saveItinerary(String email, Long tripId, TripPlan plan) {
        CreateItineraryWithDaysRequest request = new CreateItineraryWithDaysRequest();
        request.setTitle(plan.title());
        request.setCurrency(plan.currency());
        request.setSummary(String.join("\n", plan.warnings()));
        request.setDays(plan.days().stream().map(day -> dayRequest(day, plan.currency())).toList());
        ItineraryResponse saved = itineraries.createItinerary(email, tripId, request, "TRIPPILOT");

        for (int day = 0; day < plan.days().size(); day++) {
            List<Item> planned = plan.days().get(day).items();
            for (int i = 0; i < planned.size(); i++) {
                Item item = planned.get(i);
                if (item.offer() != null) {
                    Long offerId = offers.save(travelOffer(tripId, item, plan.request().needs().childAges())).getId();
                    itineraryItems.findById(saved.getDays().get(day).getItems().get(i).getId())
                            .orElseThrow().setTravelOfferId(offerId);
                }
            }
        }
    }

    private TravelOffer travelOffer(Long tripId, Item item, List<Integer> childAges) {
        Offer offer = item.offer();
        // Booking websites ask for the ages again.
        Map<String, Object> details = new LinkedHashMap<>(offer.details());
        details.put("childAges", childAges);
        if (item.place() != null && item.place().hotel() != null) {
            details.put("hotel", item.place().hotel());
        }
        TravelOffer saved = new TravelOffer();
        saved.setTripId(tripId);
        saved.setType(offer.type());
        saved.setProvider(offer.provider());
        saved.setProviderOfferId(offer.id());
        saved.setTitle(item.title());
        saved.setPrice(offer.price());
        saved.setCurrency(offer.currency());
        saved.setDetails(json.writeValueAsString(details));
        saved.setStartsAt(item.start());
        saved.setExpiresAt(LocalDateTime.ofInstant(offer.expiresAt(), ZoneOffset.UTC));
        return saved;
    }

    private static CreateTripRequest tripRequest(TripPlan plan) {
        PlanRequest details = plan.request();
        CreateTripRequest request = new CreateTripRequest();
        request.setTitle(plan.title());
        request.setDestination(plan.destination().name());
        request.setCountry("India");
        request.setOrigin(plan.origin().name());
        request.setStartDate(details.startDate());
        request.setEndDate(details.endDate());
        request.setTravelerCount(details.travelers());
        request.setEstimatedBudget(details.budget() != null ? details.budget() : plan.total());
        request.setCurrency(plan.currency());
        request.setTravelStyle(plan.comfort().name());
        return request;
    }

    private static CreateItineraryDayRequest dayRequest(Day day, String currency) {
        CreateItineraryDayRequest request = new CreateItineraryDayRequest();
        request.setDayNumber(day.number());
        request.setItineraryDate(day.date());
        request.setTitle(day.title());
        List<CreateItineraryItemRequest> items = new ArrayList<>();
        for (Item item : day.items()) {
            items.add(itemRequest(item, items.size(), currency));
        }
        request.setItems(items);
        return request;
    }

    private static CreateItineraryItemRequest itemRequest(Item item, int order, String currency) {
        CreateItineraryItemRequest request = new CreateItineraryItemRequest();
        request.setItemType(item.type().name());
        request.setTitle(item.title());
        request.setDescription(item.note());
        request.setStartTime(item.start().toLocalTime());
        // An overnight journey ends on another day; its arrival is in the description.
        if (item.end() != null && item.end().toLocalDate().equals(item.start().toLocalDate())) {
            request.setEndTime(item.end().toLocalTime());
        }
        if (item.place() != null) {
            request.setLocationName(item.place().name());
            request.setFormattedAddress(item.place().address());
            request.setLatitude(coordinate(item.place().latitude()));
            request.setLongitude(coordinate(item.place().longitude()));
        }
        request.setEstimatedCost(item.cost());
        request.setCurrency(currency);
        request.setCostSource(item.costSource().name());
        request.setSortOrder(order);
        return request;
    }

    private static java.math.BigDecimal coordinate(double value) {
        return java.math.BigDecimal.valueOf(value).setScale(7, java.math.RoundingMode.HALF_UP);
    }

    private static void requireOpen(PlanningSession session) {
        if (session.getTripId() != null || APPROVED.equals(session.getStatus())) {
            throw new ConflictException("This plan is already approved. Start a new one to plan another trip.");
        }
    }

    private PlanningSession find(User user, Long sessionId) {
        return sessions.findByIdAndUserId(sessionId, user.getId())
                .orElseThrow(() -> new TripNotFoundException("Planning session not found"));
    }

    private TripPlan plan(PlanningSession session) {
        return session.getProposal() == null ? null : json.readValue(session.getProposal(), TripPlan.class);
    }

    private SessionSummary summary(PlanningSession session) {
        String title = session.getInitialMessage();
        return new SessionSummary(session.getId(),
                title.length() > MAX_TITLE ? title.substring(0, MAX_TITLE) + "…" : title, session.getTripId());
    }

    private SessionView view(PlanningSession session) {
        SessionSummary summary = summary(session);
        return new SessionView(summary.id(), summary.title(), summary.tripId(),
                messages.findAllBySessionIdOrderBySequenceNumberAsc(session.getId()).stream()
                        .map(message -> new MessageView(message.getRole(), message.getContent())).toList(),
                plan(session));
    }
}
