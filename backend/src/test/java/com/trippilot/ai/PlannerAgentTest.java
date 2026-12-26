package com.trippilot.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.core.io.ClassPathResource;

import com.trippilot.ai.PlannerEvent.Type;
import com.trippilot.common.exception.ConflictException;
import com.trippilot.planning.entity.PlanningMessage;
import com.trippilot.planning.plan.FakeTravel;
import com.trippilot.planning.plan.TripPlan;
import com.trippilot.user.dto.PreferencesDto;

import jakarta.validation.Validation;
import tools.jackson.databind.json.JsonMapper;

class PlannerAgentTest {

    private static final String TRIP = """
            {"trip":{"origin":"Bhubaneswar","destination":"Kochi","startDate":"2027-02-10",
             "endDate":"%s","travelers":2,"transport":"FLIGHT","pace":"RELAXED"}}""";

    private final ChatModel model = mock(ChatModel.class);
    private final AiUsageLog usage = mock(AiUsageLog.class);
    private final PlanReviewer reviewer = mock(PlanReviewer.class);
    private final FakeTravel world = new FakeTravel();
    private final List<TripPlan> plans = new ArrayList<>();
    private final List<PlannerEvent> events = new ArrayList<>();
    private PlannerAgent agent;

    @BeforeEach
    void createAgent() throws Exception {
        agent = new PlannerAgent(model, world, null, world.assembler(),
                Validation.buildDefaultValidatorFactory().getValidator(), usage,
                reviewer, new TravelGuides(null), JsonMapper.builder().build(), FakeTravel.CLOCK,
                new ClassPathResource("prompts/planner.txt"), "test-model", "key");
    }

    @Test
    void buildsAPlanAndThenAnswers() {
        when(model.call(any(Prompt.class))).thenReturn(
                asksFor("build_plan", TRIP.formatted("2027-02-15")), says("Your trip is ready"));

        assertThat(reply()).isEqualTo("Your trip is ready");
        assertThat(plans).hasSize(1);
        assertThat(events).extracting(PlannerEvent::type).containsExactly(Type.STATUS, Type.PLAN, Type.STATUS);
        verify(usage).recordToolCall(eq(7L), eq("build_plan"), anyString(), eq(true), anyLong());
    }

    @Test
    void toolErrorsGoBackToTheModelSoItCanCorrectItself() {
        when(model.call(any(Prompt.class))).thenReturn(
                asksFor("build_plan", TRIP.formatted("2027-02-01")),
                asksFor("build_plan", TRIP.formatted("2027-02-15")), says("Fixed"));

        assertThat(reply()).isEqualTo("Fixed");
        assertThat(plans).hasSize(1);

        ArgumentCaptor<Prompt> prompts = ArgumentCaptor.forClass(Prompt.class);
        verify(model, times(3)).call(prompts.capture());
        String toolResults = prompts.getValue().getInstructions().stream()
                .filter(ToolResponseMessage.class::isInstance).map(ToolResponseMessage.class::cast)
                .flatMap(message -> message.getResponses().stream())
                .map(ToolResponseMessage.ToolResponse::responseData).reduce("", String::concat);
        assertThat(toolResults).contains("at least one night");
    }

    @Test
    void aProblemFoundByTheReviewerIsFixedOnceBeforeAnswering() {
        when(reviewer.review(any(), any())).thenReturn(List.of("They asked for the train."));
        when(model.call(any(Prompt.class))).thenReturn(
                asksFor("build_plan", TRIP.formatted("2027-02-15")), says("First answer"),
                asksFor("build_plan", TRIP.formatted("2027-02-16")), says("Better answer"));

        assertThat(reply()).isEqualTo("Better answer");
        assertThat(plans).hasSize(2);
        verify(reviewer, times(1)).review(any(), any());
    }

    @Test
    void unknownToolsAreRefused() {
        when(model.call(any(Prompt.class))).thenReturn(asksFor("pay_now", "{}"), says("I cannot pay"));

        assertThat(reply()).isEqualTo("I cannot pay");
        verify(usage).recordToolCall(eq(7L), eq("pay_now"), anyString(), eq(false), anyLong());
    }

    @Test
    void stopsAfterTheMaximumNumberOfSteps() {
        when(model.call(any(Prompt.class))).thenReturn(asksFor("get_my_preferences", "{}"));

        assertThat(reply()).contains("more steps than it should");
        verify(model, times(PlannerAgent.MAX_STEPS)).call(any(Prompt.class));
    }

    @Test
    void doesNotCallTheModelOnceTheDailyLimitIsReached() {
        doThrow(new ConflictException("limit")).when(usage).requireBudget(3L);

        assertThatThrownBy(this::reply).isInstanceOf(ConflictException.class);
        verify(model, never()).call(any(Prompt.class));
    }

    private String reply() {
        return agent.reply(new PlannerAgent.Context(3L, 7L,
                new PreferencesDto(null, null, null, List.of(), List.of()), List.of(),
                List.of(new PlanningMessage(7L, 1, PlanningMessage.USER, "Plan a trip to Kochi")), null),
                plans::add, events::add);
    }

    private static ChatResponse says(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }

    private static ChatResponse asksFor(String tool, String arguments) {
        return new ChatResponse(List.of(new Generation(AssistantMessage.builder().content("")
                .toolCalls(List.of(new ToolCall("call-1", "function", tool, arguments))).build())));
    }
}
