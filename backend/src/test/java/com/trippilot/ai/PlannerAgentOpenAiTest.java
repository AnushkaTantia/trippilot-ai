package com.trippilot.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.core.io.ClassPathResource;

import com.sun.net.httpserver.HttpServer;
import com.trippilot.planning.entity.PlanningMessage;
import com.trippilot.planning.plan.FakeTravel;
import com.trippilot.planning.plan.TripPlan;
import com.trippilot.user.dto.PreferencesDto;

import jakarta.validation.Validation;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Uses the real OpenAI client, to check what is actually sent and understood. */
class PlannerAgentOpenAiTest {

    private static final String TRIP = """
            {"trip":{"origin":"Bhubaneswar","destination":"Kochi","startDate":"2027-02-10",
             "endDate":"2027-02-15","travelers":2}}""";

    private final JsonMapper json = JsonMapper.builder().build();
    private final List<JsonNode> requests = new ArrayList<>();
    private HttpServer openAi;

    @BeforeEach
    void startServer() throws Exception {
        openAi = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        openAi.createContext("/", exchange -> {
            JsonNode request = json.readTree(exchange.getRequestBody().readAllBytes());
            requests.add(request);
            byte[] answer = json.writeValueAsString(answerTo(request)).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, answer.length);
            try (var body = exchange.getResponseBody()) {
                body.write(answer);
            }
        });
        openAi.start();
    }

    @AfterEach
    void stopServer() {
        openAi.stop(0);
    }

    /** Asks for a plan first, then answers, then finds nothing to complain about as the reviewer. */
    private Map<String, Object> answerTo(JsonNode request) {
        Map<String, Object> message = switch (requests.size()) {
            case 1 -> Map.of("role", "assistant", "tool_calls", List.of(Map.of("id", "call_1", "type", "function",
                    "function", Map.of("name", "build_plan", "arguments", TRIP))));
            case 2 -> Map.of("role", "assistant", "content", "Your trip is ready");
            default -> Map.of("role", "assistant", "content", "{\"problems\":[]}");
        };
        return Map.of("id", "1", "object", "chat.completion", "created", 1, "model", request.path("model").asString(),
                "choices", List.of(Map.of("index", 0, "message", message,
                        "finish_reason", message.containsKey("tool_calls") ? "tool_calls" : "stop")),
                "usage", Map.of("prompt_tokens", 10, "completion_tokens", 5, "total_tokens", 15));
    }

    @Test
    void toolsAreOfferedCalledAndAnsweredThroughTheRealClient() throws Exception {
        OpenAiChatModel model = OpenAiChatModel.builder().options(OpenAiChatOptions.builder()
                .baseUrl("http://localhost:" + openAi.getAddress().getPort() + "/v1").apiKey("test-key")
                .model("test-model").build()).build();
        AiUsageLog usage = mock(AiUsageLog.class);
        FakeTravel world = new FakeTravel();
        PlannerAgent agent = new PlannerAgent(model, world, null, world.assembler(),
                Validation.buildDefaultValidatorFactory().getValidator(), usage,
                new PlanReviewer(model, usage, json, "test-model"), new TravelGuides(null), json,
                FakeTravel.CLOCK, new ClassPathResource("prompts/planner.txt"), "test-model", "test-key");
        List<TripPlan> plans = new ArrayList<>();

        String reply = agent.reply(new PlannerAgent.Context(3L, 7L,
                new PreferencesDto(null, null, null, List.of(), List.of()), List.of(),
                List.of(new PlanningMessage(7L, 1, PlanningMessage.USER, "Plan a trip to Kochi")), null),
                plans::add, event -> { });

        assertThat(reply).isEqualTo("Your trip is ready");
        assertThat(plans).hasSize(1);
        assertThat(requests).hasSize(3);
        assertThat(requests).allSatisfy(request ->
                assertThat(request.path("model").asString()).isEqualTo("test-model"));
        assertThat(requests.get(0).path("tools").findValuesAsString("name")).contains("build_plan", "search_places");
        JsonNode toolResult = requests.get(1).path("messages").get(requests.get(1).path("messages").size() - 1);
        assertThat(toolResult.path("role").asString()).isEqualTo("tool");
        assertThat(toolResult.path("tool_call_id").asString()).isEqualTo("call_1");
        assertThat(requests.get(2).path("tools").isMissingNode()).isTrue();
    }
}
