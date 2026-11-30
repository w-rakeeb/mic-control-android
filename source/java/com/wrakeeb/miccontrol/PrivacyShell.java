package com.wrakeeb.miccontrol;

import android.os.Binder;
import android.os.Parcel;
import android.os.RemoteException;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

public final class PrivacyShell extends IPrivacyShell.Stub {
    @Override public boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
        if (code == 16777115 && Binder.getCallingUid() == android.os.Process.myUid()) System.exit(0);
        return super.onTransact(code, data, reply, flags);
    }

    @Override public int status(int user) {
        checkUser(user);
        return read(user);
    }

    @Override public int setBlocked(int user, boolean blocked) {
        checkUser(user);
        int before = read(user);
        if (before == PrivacyState.UNKNOWN) return before;
        if (PrivacyState.softwareBlocked(before) != blocked) {
            command("cmd", "sensor_privacy", blocked ? "enable" : "disable", Integer.toString(user), "microphone");
        }
        return read(user);
    }

    private static int read(int user) {
        return PrivacyState.parse(command("dumpsys", "-t", "2", "sensor_privacy"), user);
    }

    private static void checkUser(int user) {
        if (user < 0 || Binder.getCallingUid() / 100000 != user) {
            throw new SecurityException("Cannot change microphone access for another Android profile.");
        }
    }

    private static String command(String... args) {
        Process process = null;
        try {
            process = new ProcessBuilder(args).redirectErrorStream(true).start();
            Process child = process;
            FutureTask<String> capture = new FutureTask<>(() -> {
                try (InputStream input = child.getInputStream(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                    byte[] chunk = new byte[2048];
                    int size;
                    while ((size = input.read(chunk)) != -1) {
                        if (output.size() + size > 262144) throw new IllegalStateException("Android response is too large.");
                        output.write(chunk, 0, size);
                    }
                    return new String(output.toByteArray(), StandardCharsets.UTF_8);
                }
            });
            Thread reader = new Thread(capture, "privacy-output");
            reader.setDaemon(true);
            reader.start();
            if (!child.waitFor(4, TimeUnit.SECONDS) || child.exitValue() != 0) {
                throw new IllegalStateException("Android rejected the microphone privacy request.");
            }
            return capture.get(1, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Microphone request interrupted.", e);
        } catch (Exception e) {
            throw new IllegalStateException("Could not complete the microphone privacy request.", e);
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
        }
    }
}