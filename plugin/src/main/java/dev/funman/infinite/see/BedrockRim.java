package dev.funman.infinite.see;

import java.awt.Color;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.entity.Player;

/**
 * Bedrock-only rim presentation. Java keeps chunk remapping. Floodgate players
 * get a short camera fade on the cross (hides the world-switch pop) and the
 * pack fog {@code infinite:rim} while they stand in the overhang.
 * Geyser is optional and reached by reflection so this plugin still loads
 * without it on the compile classpath.
 */
public final class BedrockRim {
    public static final String FOG_ID = "infinite:rim";

    private static boolean loggedFailure;

    private BedrockRim() {}

    public static boolean isBedrock(Player player) {
        try {
            Class<?> api = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
            Object instance = api.getMethod("getInstance").invoke(null);
            Object result = api.getMethod("isFloodgatePlayer", UUID.class).invoke(instance, player.getUniqueId());
            return Boolean.TRUE.equals(result);
        } catch (ReflectiveOperationException | LinkageError ex) {
            return false;
        }
    }

    public static void fadeOnCross(Player player, Logger log) {
        if (!isBedrock(player)) {
            return;
        }
        try {
            Object camera = camera(player);
            if (camera == null) {
                return;
            }
            Class<?> fadeClass = Class.forName("org.geysermc.geyser.api.bedrock.camera.CameraFade");
            Object builder = fadeClass.getMethod("builder").invoke(null);
            builder = builder.getClass().getMethod("color", Color.class).invoke(builder, Color.BLACK);
            builder = builder.getClass().getMethod("fadeInSeconds", float.class).invoke(builder, 0.15f);
            builder = builder.getClass().getMethod("fadeHoldSeconds", float.class).invoke(builder, 0.15f);
            builder = builder.getClass().getMethod("fadeOutSeconds", float.class).invoke(builder, 0.35f);
            Object fade = builder.getClass().getMethod("build").invoke(builder);
            camera.getClass().getMethod("sendCameraFade", fadeClass).invoke(camera, fade);
        } catch (ReflectiveOperationException | LinkageError ex) {
            logOnce(log, ex);
        }
    }

    public static void fogNearRim(Player player, Logger log) {
        if (!isBedrock(player)) {
            return;
        }
        fog(player, log, "sendFog");
    }

    public static void clearFog(Player player, Logger log) {
        if (!isBedrock(player)) {
            return;
        }
        fog(player, log, "removeFog");
    }

    private static void fog(Player player, Logger log, String method) {
        try {
            Object camera = camera(player);
            if (camera == null) {
                return;
            }
            Method call = camera.getClass().getMethod(method, String[].class);
            call.invoke(camera, (Object) new String[] {FOG_ID});
        } catch (ReflectiveOperationException | LinkageError ex) {
            logOnce(log, ex);
        }
    }

    private static Object camera(Player player) throws ReflectiveOperationException {
        Class<?> geyser = Class.forName("org.geysermc.geyser.api.GeyserApi");
        Object api = geyser.getMethod("api").invoke(null);
        Object connection = geyser.getMethod("connectionByUuid", UUID.class).invoke(api, player.getUniqueId());
        if (connection == null) {
            return null;
        }
        return connection.getClass().getMethod("camera").invoke(connection);
    }

    private static void logOnce(Logger log, Throwable ex) {
        if (!loggedFailure) {
            loggedFailure = true;
            log.log(Level.FINE, "Bedrock camera/fog was not sent", ex);
        }
    }
}
