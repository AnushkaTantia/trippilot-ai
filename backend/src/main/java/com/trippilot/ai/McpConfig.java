package com.trippilot.ai;

import java.util.List;
import java.util.stream.Stream;

import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.trippilot.places.PlaceProvider;
import com.trippilot.places.WeatherService;
import com.trippilot.planning.plan.PlanAssembler;
import com.trippilot.user.dto.PreferencesDto;

import jakarta.validation.Validator;

/**
 * Offers the planning tools to other AI assistants over the Model Context Protocol. They can look
 * things up and price a plan. Saving, booking and paying are only possible in the app.
 */
@Configuration
class McpConfig {

    /** Personal data and tools that need our own AI key stay private. */
    private static final List<String> SHARED =
            List.of("search_places", "get_weather", "compare_destinations", "build_plan");

    @Bean
    ToolCallbackProvider sharedTools(PlaceProvider places, WeatherService weather, PlanAssembler assembler,
            Validator validator) {
        PlannerTools tools = new PlannerTools(places, weather, assembler, validator, null,
                new PreferencesDto(null, null, null, List.of(), List.of()), plan -> { });
        ToolCallback[] shared = Stream.of(ToolCallbacks.from(tools))
                .filter(tool -> SHARED.contains(tool.getToolDefinition().name())).toArray(ToolCallback[]::new);
        return ToolCallbackProvider.from(shared);
    }
}
