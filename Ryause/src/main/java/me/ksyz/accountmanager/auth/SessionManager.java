package me.ksyz.accountmanager.auth;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Session;
import org.apache.commons.lang3.StringUtils;

import java.lang.reflect.Field;

public class SessionManager {
    private static Field field = null;
    private static Session launchSession = null;

    private static Minecraft mc() {
        return Minecraft.getMinecraft();
    }

    private static Field getField() {
        if (field == null) {
            try {
                for (Field f : Minecraft.class.getDeclaredFields()) {
                    if (!f.getType().isAssignableFrom(Session.class)) {
                        continue;
                    }
                    field = f;
                    field.setAccessible(true);
                    break;
                }
            } catch (Exception e) {
                field = null;
            }
        }
        return field;
    }

    public static void captureLaunchSession() {
        if (launchSession != null) {
            return;
        }

        Minecraft minecraft = mc();
        if (minecraft == null) {
            return;
        }

        Session current = minecraft.getSession();
        if (current == null || StringUtils.isBlank(current.getUsername())) {
            return;
        }

        launchSession = copySession(current);
    }

    public static Session getLaunchSession() {
        return launchSession;
    }

    public static boolean isUsingLaunchSession() {
        if (launchSession == null) {
            return true;
        }

        Session current = get();
        if (current == null) {
            return true;
        }

        return safe(launchSession.getUsername()).equals(safe(current.getUsername()))
                && safe(launchSession.getPlayerID()).equals(safe(current.getPlayerID()))
                && safe(launchSession.getToken()).equals(safe(current.getToken()));
    }

    public static void restoreLaunchSession() {
        if (launchSession == null) {
            return;
        }
        set(copySession(launchSession));
    }

    public static Session get() {
        Minecraft minecraft = mc();
        return minecraft != null ? minecraft.getSession() : null;
    }

    public static void set(Session session) {
        Minecraft minecraft = mc();
        if (minecraft == null || session == null) {
            return;
        }
        try {
            Field sessionField = getField();
            if (sessionField != null) {
                sessionField.set(minecraft, session);
            }
        } catch (Exception ignored) {
        }
    }

    private static Session copySession(Session session) {
        return new Session(
                safe(session.getUsername()),
                safe(session.getPlayerID()),
                safe(session.getToken()),
                sessionType(session)
        );
    }

    private static String sessionType(Session session) {
        if (session.getSessionType() != null) {
            return session.getSessionType().toString();
        }
        return Session.Type.MOJANG.toString();
    }

    private static String safe(String value) {
        return value != null ? value : "";
    }
}
