package com.trippilot.places;

/** A free photo and what its licence asks us to show with it. */
public record Photo(String url, String page, String author, String license, String licenseUrl) { }
