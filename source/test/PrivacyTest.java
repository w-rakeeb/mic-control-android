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
        assert PrivacyState.hardBlocked(PrivacyState.parse(dump, 10));
        assert !PrivacyState.hardBlocked(PrivacyState.parse(dump, 0));
        assert !PrivacyState.hardBlocked(PrivacyState.SOFTWARE | PrivacyState.EXCEPTIONS);
        assert !PrivacyState.hardBlocked(PrivacyState.UNKNOWN);
        Object home = new Object(), tile = new Object();
        MuteGuard guard = new MuteGuard();
        assert !guard.confirm(home, false, 0);
        assert !guard.confirm(home, false, 30);
        assert !guard.confirm(tile, false, 250);
        assert !guard.confirm(tile, true, 480);
        assert guard.confirm(tile, true, 795);
        assert !guard.pending(tile, true);
        assert !guard.confirm(home, false, 1100);
        assert !guard.confirm(home, false, 3100);
        guard.clear();
        assert !guard.confirm(home, false, 3250);
        assert guard.confirm(home, false, 3650);
        assert MuteGuard.assess(true, -1, false, true, true) == MuteGuard.Risk.CHECK_LOCK;
        assert MuteGuard.assess(true, 0, false, true, true) == MuteGuard.Risk.LOCK_LOST;
        assert MuteGuard.assess(true, PrivacyState.SOFTWARE, false, true, true) == MuteGuard.Risk.NONE;
        assert MuteGuard.assess(false, 0, true, true, false) == MuteGuard.Risk.MUTE_LOST;
        assert MuteGuard.assess(false, 0, true, false, true) == MuteGuard.Risk.UNKNOWN_MUTE;
        assert MuteGuard.assess(false, 0, false, true, false) == MuteGuard.Risk.NONE;
        assert RadialMenu.order("TQATA",false).equals("TQA");
        assert RadialMenu.order("L",false).equals("ATHQ");
        assert RadialMenu.order("",true).equals("ALTHQ");
        assert RadialMenu.move("ATH",1,0).equals("TAH");
        assert RadialMenu.move("THA",0,-1).equals("THA");
        int[] screen = {12, 36, 352, 734};
        for (int i = 1; i <= 5; i++) checkArc(screen, new int[]{296, 36, 352, 92}, i);
        checkArc(screen, new int[]{12, 678, 68, 734}, 5);
        checkArc(screen, new int[]{181, 345, 352, 401}, 4);
        System.out.println("Privacy, double-tap, watchdog, menu order and layout checks passed.");
    }

    private static void checkArc(int[] screen, int[] anchor, int count) {
        int[][] slots = RadialMenu.place(screen, anchor, count, 48, 3);
        assert slots != null && slots.length == count;
        for (int i = 0; i < count; i++) {
            int[] a = slots[i];
            assert a[0] >= screen[0] && a[0] + 48 <= screen[2];
            assert a[1] >= screen[1] && a[1] + 48 <= screen[3];
            assert a[0] + 48 <= anchor[0] - 3 || a[0] >= anchor[2] + 3
                    || a[1] + 48 <= anchor[1] - 3 || a[1] >= anchor[3] + 3;
            for (int j = 0; j < i; j++) {
                assert Math.abs(a[0] - slots[j][0]) >= 48 || Math.abs(a[1] - slots[j][1]) >= 48;
            }
        }
    }
}
