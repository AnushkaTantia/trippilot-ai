package com.trippilot.auth.service;

import java.util.LinkedHashMap;
import java.util.Map;

/** Says in a few words where somebody is signed in, such as "Chrome on Android". */
final class DeviceName {

    // The order matters: Edge also calls itself Chrome, and Chrome also calls itself Safari.
    private static final Map<String, String> BROWSERS = new LinkedHashMap<>();
    private static final Map<String, String> SYSTEMS = new LinkedHashMap<>();

    static {
        BROWSERS.put("Edg", "Edge");
        BROWSERS.put("OPR/", "Opera");
        BROWSERS.put("SamsungBrowser", "Samsung Internet");
        BROWSERS.put("Firefox", "Firefox");
        BROWSERS.put("FxiOS", "Firefox");
        BROWSERS.put("Chrome", "Chrome");
        BROWSERS.put("CriOS", "Chrome");
        BROWSERS.put("Safari", "Safari");
        SYSTEMS.put("iPhone", "iPhone");
        SYSTEMS.put("iPad", "iPad");
        SYSTEMS.put("Android", "Android");
        SYSTEMS.put("Windows", "Windows");
        SYSTEMS.put("CrOS", "a Chromebook");
        SYSTEMS.put("Mac OS", "a Mac");
        SYSTEMS.put("Linux", "Linux");
    }

    private DeviceName() {
    }

    static String of(String userAgent) {
        String browser = find(BROWSERS, userAgent);
        String system = find(SYSTEMS, userAgent);
        if (browser == null || system == null) {
            return "Unknown device";
        }
        return browser + " on " + system;
    }

    private static String find(Map<String, String> names, String userAgent) {
        return names.entrySet().stream()
                .filter(name -> userAgent != null && userAgent.contains(name.getKey()))
                .map(Map.Entry::getValue).findFirst().orElse(null);
    }
}
