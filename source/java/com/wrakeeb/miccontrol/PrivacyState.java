package com.wrakeeb.miccontrol;

final class PrivacyState {
    static final int UNKNOWN = -1;
    static final int SOFTWARE = 1;
    static final int HARDWARE = 2;
    static final int EXCEPTIONS = 4;

    // shortcut: Android exposes this diagnostic format to shell; replace with a public state API if Android adds one.
    static int parse(String dump, int user) {
        if (!dump.contains("SENSOR PRIVACY MANAGER STATE") || !dump.trim().endsWith("}")) return UNKNOWN;
        int flags = 0;
        int profile = -1;
        int sensor = -1;
        int toggle = 1;
        boolean recognized = false;
        for (String raw : dump.split("\\R")) {
            String line = raw.trim();
            try {
                if (line.startsWith("user_id=")) {
                    profile = Integer.parseInt(line.substring(8));
                    sensor = -1;
                    recognized = true;
                } else if (line.startsWith("sensor=")) {
                    sensor = Integer.parseInt(line.substring(7));
                    toggle = 1;
                } else if (line.startsWith("toggle_type=")) {
                    toggle = Integer.parseInt(line.substring(12));
                } else if (profile == user && sensor == 1) {
                    int state;
                    if (line.startsWith("state_type=")) state = Integer.parseInt(line.substring(11));
                    else if (line.equals("is_enabled=true")) state = 1;
                    else if (line.equals("is_enabled=false")) state = 2;
                    else continue;
                    if (state < 1 || state > 3 || toggle < 1 || toggle > 2) return UNKNOWN;
                    if (state != 2) flags |= toggle == 1 ? SOFTWARE : HARDWARE;
                    if (state == 3) flags |= EXCEPTIONS;
                }
                if (line.equals("users=[]") || line.startsWith("storage_implementation=")) recognized = true;
            } catch (NumberFormatException e) {
                return UNKNOWN;
            }
        }
        return recognized ? flags : UNKNOWN;
    }

    static boolean blocked(int state) { return state > 0; }
    static boolean softwareBlocked(int state) { return state >= 0 && (state & SOFTWARE) != 0; }
    static boolean hardBlocked(int state) { return softwareBlocked(state) && (state & EXCEPTIONS) == 0; }
}
