package com.trippilot.ai;

/** Something the browser is told about while the AI works. */
public record PlannerEvent(Type type, Object data) {

    public enum Type { STATUS, PLAN, MESSAGE, ERROR, DONE }
}
