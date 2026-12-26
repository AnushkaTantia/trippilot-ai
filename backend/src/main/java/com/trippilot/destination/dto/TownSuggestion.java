package com.trippilot.destination.dto;

/** A town to pick from a list, with its state so that towns with the same name can be told apart. */
public record TownSuggestion(String name, String fullName) { }
