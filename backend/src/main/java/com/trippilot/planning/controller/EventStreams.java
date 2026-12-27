package com.trippilot.planning.controller;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.trippilot.common.provider.ProviderException;
import com.trippilot.planning.plan.PlanStep;

import jakarta.annotation.PreDestroy;

/** Does the work of event streams in the background, so that the browser hears about it at once. */
@Component
class EventStreams {

    private static final Logger log = LoggerFactory.getLogger(EventStreams.class);

    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();

    void run(EventStream stream, Runnable work) {
        workers.execute(() -> {
            work.run();
            stream.complete();
        });
    }

    /**
     * Makes a plan and tells each step as a "step" event. Ends with "done" and the plan, or with
     * "error" and a text for the user.
     */
    EventStream plan(Function<Consumer<PlanStep>, Object> planner) {
        EventStream stream = new EventStream();
        run(stream, () -> {
            try {
                stream.tell("done", planner.apply(step -> stream.tell("step", step.name())));
            } catch (IllegalArgumentException | ProviderException e) {
                stream.tell("error", e.getMessage());
            } catch (RuntimeException e) {
                log.error("A plan failed", e);
                stream.tell("error", "Something went wrong. Please try again.");
            }
        });
        return stream;
    }

    @PreDestroy
    void stop() {
        workers.shutdown();
    }
}
