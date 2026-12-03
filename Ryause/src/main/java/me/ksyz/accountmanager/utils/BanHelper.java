package me.ksyz.accountmanager.utils;

import org.apache.commons.lang3.StringUtils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class BanHelper {
    private static final Pattern COLOR_CODE = Pattern.compile("\u00a7.");
    private static final Pattern DURATION_PART = Pattern.compile("(\\d+)([dhms])", Pattern.CASE_INSENSITIVE);
    private static final Pattern TEMP_BAN = Pattern.compile(
            "(?:temporarily banned|temporarily blocked) for\\s+(.+?)\\s+from this server",
            Pattern.CASE_INSENSITIVE
    );

    private BanHelper() {
    }

    /**
     * @return {@code null} if not a ban message, {@code -1L} for permanent, otherwise unban timestamp
     */
    public static Long parseDisconnectMessage(String message) {
        if (message == null || message.isEmpty()) {
            return null;
        }

        String firstBlock = message.split("\\n\\n")[0].trim();

        // ksyz / Lumiere formatted Hypixel messages (with color codes)
        if (firstBlock.equals("\u00a7r\u00a7cYou are permanently banned from this server!")
                || firstBlock.equals("\u00a7r\u00a7cYour account has been blocked.")) {
            return -1L;
        }

        if (firstBlock.matches("\u00a7r\u00a7cYou are temporarily banned for \u00a7r\u00a7f.*\u00a7r\u00a7c from this server!")
                || firstBlock.matches("\u00a7r\u00a7cYour account is temporarily blocked for \u00a7r\u00a7f.*\u00a7r\u00a7c from this server!")) {
            Long endTime = parseDurationEndTime(StringUtils.substringBetween(firstBlock, "\u00a7r\u00a7f", "\u00a7r\u00a7c"));
            if (endTime != null) {
                return endTime;
            }
        }

        // Modern Hypixel formatted messages (without reset codes)
        String strippedFormatted = stripColorCodes(firstBlock).trim();
        Long fromFormatted = parsePlainBanMessage(strippedFormatted);
        if (fromFormatted != null) {
            return fromFormatted;
        }

        // Try extracting duration directly from formatted text
        String duration = StringUtils.substringBetween(firstBlock, "\u00a7f", "\u00a7c");
        if (duration == null) {
            duration = StringUtils.substringBetween(firstBlock, "\u00a7r\u00a7f", "\u00a7r\u00a7c");
        }
        if (duration != null) {
            Long endTime = parseDurationEndTime(duration);
            if (endTime != null && looksLikeTempBan(strippedFormatted)) {
                return endTime;
            }
        }

        return parsePlainBanMessage(stripColorCodes(message.split("\\n")[0]).trim());
    }

    private static boolean looksLikeTempBan(String text) {
        String lower = text.toLowerCase();
        return lower.contains("temporarily banned") || lower.contains("temporarily blocked");
    }

    private static Long parsePlainBanMessage(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }

        String lower = text.toLowerCase();
        if (lower.contains("permanently banned from this server")
                || lower.contains("your account has been blocked")) {
            return -1L;
        }

        Matcher tempBan = TEMP_BAN.matcher(text);
        if (tempBan.find()) {
            return parseDurationEndTime(tempBan.group(1));
        }

        return null;
    }

    public static String formatBanStatus(long unbanTime) {
        if (unbanTime < 0L) {
            return "&4&l\u26a0";
        }

        long currentTime = System.currentTimeMillis();
        if (unbanTime <= currentTime) {
            return "&2&l\u2714";
        }

        long diff = unbanTime - currentTime;
        long s = diff / 1000L % 60L;
        long m = diff / 60000L % 60L;
        long h = diff / 3600000L % 24L;
        long d = diff / 86400000L;

        String unban = String.format(
                "%s%s%s%s",
                d > 0L ? String.format("%dd", d) : "",
                h > 0L ? String.format(" %dh", h) : "",
                m > 0L ? String.format(" %dm", m) : "",
                s > 0L ? String.format(" %ds", s) : ""
        ).trim();
        return unban + " &c&l\u26a0";
    }

    public static String stripColorCodes(String text) {
        if (text == null) {
            return "";
        }
        return COLOR_CODE.matcher(text).replaceAll("");
    }

    public static Long parseDurationEndTime(String durationText) {
        if (durationText == null || durationText.trim().isEmpty()) {
            return null;
        }

        long endTime = System.currentTimeMillis();
        boolean found = false;
        Matcher matcher = DURATION_PART.matcher(stripColorCodes(durationText));

        while (matcher.find()) {
            found = true;
            long value = Long.parseLong(matcher.group(1));
            switch (matcher.group(2).toLowerCase()) {
                case "d":
                    endTime += value * 86400000L;
                    break;
                case "h":
                    endTime += value * 3600000L;
                    break;
                case "m":
                    endTime += value * 60000L;
                    break;
                case "s":
                    endTime += value * 1000L;
                    break;
                default:
                    break;
            }
        }

        return found ? endTime : null;
    }
}
