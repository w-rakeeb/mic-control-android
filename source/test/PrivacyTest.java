package com.wrakeeb.miccontrol;
public final class PrivacyTest {
    public static void main(String[] args) {
        String dump = "SENSOR PRIVACY MANAGER STATE (dumpsys sensor_privacy)\n{\n"
                + "users=[\n{\nuser_id=0\nsensors={\nsensor=1\ntoggles={\ntoggle_type=1\nstate_type=2\n}\n"
                + "toggles={\ntoggle_type=2\nstate_type=1\n}\n}\nsensors={\nsensor=2\nstate_type=1\n}\n}\n"
                + "{\nuser_id=10\nsensors={\nsensor=1\ntoggle_type=1\nstate_type=1\n}\n}\n]\n}";
        assert PrivacyState.parse(dump, 0) == PrivacyState.HARDWARE;
        assert PrivacyState.parse(dump, 10) == PrivacyState.SOFTWARE;
        assert PrivacyState.parse(dump, 11) == 0;
        assert PrivacyState.parse("Permission Denial", 0) == PrivacyState.UNKNOWN;
        assert PrivacyState.parse(dump.replace("state_type=2", "state_type=3"), 0)
                == (PrivacyState.HARDWARE | PrivacyState.SOFTWARE | PrivacyState.EXCEPTIONS);
        assert PrivacyState.parse(dump.substring(0,dump.length()-1), 0) == PrivacyState.UNKNOWN;
        System.out.println("Microphone privacy parser checks passed.");
    }
}