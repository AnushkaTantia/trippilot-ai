package com.trippilot.planning.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.function.Consumer;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.trippilot.common.exception.TripNotFoundException;
import com.trippilot.planning.entity.GuestPlan;
import com.trippilot.planning.plan.Choices;
import com.trippilot.planning.plan.PlanAssembler;
import com.trippilot.planning.plan.PlanRequest;
import com.trippilot.planning.plan.PlanStep;
import com.trippilot.planning.plan.TripOptions;
import com.trippilot.planning.plan.TripPlaces;
import com.trippilot.planning.plan.TripPlan;
import com.trippilot.planning.repository.GuestPlanRepository;
import com.trippilot.planning.service.PlanningService.SessionView;

import tools.jackson.databind.json.JsonMapper;

/**
 * Lets people plan before they have an account. The plan stays on the server, so nobody can change
 * its prices, and moves into the account when they sign up. It is deleted after a week.
 */
@Service
public class GuestPlanService {

    public record GuestPlanView(String key, TripPlan plan) { }

    static final Duration KEEP = Duration.ofDays(7);

    private final GuestPlanRepository plans;
    private final PlanningService planning;
    private final PlanAssembler assembler;
    private final TransactionTemplate transaction;
    private final JsonMapper json;
    private final Clock clock;

    public GuestPlanService(GuestPlanRepository plans, PlanningService planning, PlanAssembler assembler,
            TransactionTemplate transaction, JsonMapper json, Clock clock) {
        this.plans = plans;
        this.planning = planning;
        this.assembler = assembler;
        this.transaction = transaction;
        this.json = json;
        this.clock = clock;
    }

    public GuestPlanView create(PlanRequest request, Consumer<PlanStep> progress) {
        TripPlan plan = assembler.assemble(request, progress);
        String key = UUID.randomUUID().toString();
        plans.save(new GuestPlan(key, plan.title(), json.writeValueAsString(plan), now().plus(KEEP)));
        return new GuestPlanView(key, plan);
    }

    public GuestPlanView get(String key) {
        GuestPlan found = plans.findByIdAndSessionIdIsNullAndExpiresAtAfter(key, now())
                .orElseThrow(GuestPlanService::notFound);
        return new GuestPlanView(key, json.readValue(found.getPlan(), TripPlan.class));
    }

    public TripOptions options(String key) {
        return assembler.options(get(key).plan());
    }

    public TripPlaces places(String key) {
        return assembler.places(get(key).plan());
    }

    /** Plans the same trip again with what somebody chose or changed. */
    public GuestPlanView choose(String key, Choices choices) {
        TripPlan plan = assembler.choose(get(key).plan(), choices);
        return transaction.execute(status -> {
            GuestPlan found = plans.findForUpdate(key, now()).filter(kept -> kept.getSessionId() == null)
                    .orElseThrow(GuestPlanService::notFound);
            found.replaceWith(plan.title(), json.writeValueAsString(plan));
            return new GuestPlanView(key, plan);
        });
    }

    /** Moves the plan into an account. Doing it again gives the same person the same plan. */
    public SessionView claim(String email, String key) {
        return transaction.execute(status -> {
            GuestPlan found = plans.findForUpdate(key, now()).orElseThrow(GuestPlanService::notFound);
            if (found.getSessionId() != null) {
                return planning.get(email, found.getSessionId());
            }
            SessionView session = planning.keep(email, found.getTitle(), found.getPlan());
            found.takenInto(session.id());
            return session;
        });
    }

    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1M")
    @Transactional
    public void deleteExpired() {
        plans.deleteExpired(now());
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }

    private static TripNotFoundException notFound() {
        return new TripNotFoundException("This plan is no longer here.");
    }
}
