package me.ksyz.accountmanager.auth;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.apache.commons.lang3.StringUtils;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class CookieStore {
    private static final Gson GSON = new Gson();
    private static final int FORMAT_VERSION = 2;

    private final List<StoredCookie> cookies = new ArrayList<StoredCookie>();

    void put(StoredCookie cookie) {
        if (cookie == null || StringUtils.isBlank(cookie.name) || StringUtils.isBlank(cookie.value)) {
            return;
        }
        if ("Disabled".equalsIgnoreCase(cookie.value)) {
            return;
        }

        for (int i = 0; i < cookies.size(); i++) {
            StoredCookie existing = cookies.get(i);
            if (sameSlot(existing, cookie)) {
                cookies.set(i, cookie);
                return;
            }
        }
        cookies.add(cookie);
    }

    void put(String domain, String path, String name, String value, boolean secure) {
        put(new StoredCookie(domain, path, name, value, secure));
    }

    void putAll(CookieStore other) {
        if (other == null) {
            return;
        }
        for (StoredCookie cookie : other.cookies) {
            put(cookie);
        }
    }

    boolean isEmpty() {
        return cookies.isEmpty();
    }

    List<StoredCookie> snapshot() {
        return new ArrayList<StoredCookie>(cookies);
    }

    String buildCookieHeader(URI uri, List<String> preferredOrder) {
        ArrayList<StoredCookie> matching = new ArrayList<StoredCookie>();
        for (StoredCookie cookie : cookies) {
            if (cookie.matches(uri)) {
                matching.add(cookie);
            }
        }
        if (matching.isEmpty()) {
            return "";
        }

        ArrayList<String> orderedNames = new ArrayList<String>();
        if (preferredOrder != null) {
            orderedNames.addAll(preferredOrder);
        }
        for (StoredCookie cookie : matching) {
            if (!orderedNames.contains(cookie.name)) {
                orderedNames.add(cookie.name);
            }
        }

        LinkedHashMap<String, String> values = new LinkedHashMap<String, String>();
        for (StoredCookie cookie : matching) {
            values.put(cookie.name, cookie.value);
        }

        StringBuilder header = new StringBuilder();
        for (String name : orderedNames) {
            if (!values.containsKey(name)) {
                continue;
            }
            if (header.length() > 0) {
                header.append("; ");
            }
            header.append(name).append('=').append(values.get(name));
        }
        return header.toString();
    }

    String buildCookieHeader(URI uri) {
        return buildCookieHeader(uri, null);
    }

    String buildCookieHeader(List<String> preferredOrder) {
        LinkedHashMap<String, String> flat = toFlatMap();
        StringBuilder header = new StringBuilder();
        ArrayList<String> ordered = new ArrayList<String>(preferredOrder);
        for (String name : flat.keySet()) {
            if (!ordered.contains(name)) {
                ordered.add(name);
            }
        }
        for (String name : ordered) {
            if (!flat.containsKey(name)) {
                continue;
            }
            if (header.length() > 0) {
                header.append("; ");
            }
            header.append(name).append('=').append(flat.get(name));
        }
        return header.toString();
    }

    LinkedHashMap<String, String> toFlatMap() {
        LinkedHashMap<String, String> flat = new LinkedHashMap<String, String>();
        for (StoredCookie cookie : cookies) {
            flat.put(cookie.name, cookie.value);
        }
        return flat;
    }

    String findValue(String cookieName) {
        for (int i = cookies.size() - 1; i >= 0; i--) {
            StoredCookie cookie = cookies.get(i);
            if (cookieName.equals(cookie.name)) {
                return cookie.value;
            }
        }
        return null;
    }

    String findMinecraftNetValue(String cookieName) {
        for (int i = cookies.size() - 1; i >= 0; i--) {
            StoredCookie cookie = cookies.get(i);
            if (!cookieName.equals(cookie.name)) {
                continue;
            }
            String domain = cookie.domain == null ? "" : cookie.domain.toLowerCase(Locale.ROOT);
            if (domain.contains("minecraft.net")) {
                return cookie.value;
            }
        }
        return null;
    }

    boolean hasRequiredAuthCookies() {
        LinkedHashMap<String, String> flat = toFlatMap();
        return flat.containsKey("__Host-MSAAUTH")
                || flat.containsKey("__Host-MSAAUTHP")
                || flat.containsKey("JSH")
                || flat.containsKey("JSHP");
    }

    String serialize() {
        JsonObject root = new JsonObject();
        root.addProperty("v", FORMAT_VERSION);
        JsonArray array = new JsonArray();
        for (StoredCookie cookie : cookies) {
            JsonObject entry = new JsonObject();
            entry.addProperty("domain", cookie.domain);
            entry.addProperty("path", cookie.path);
            entry.addProperty("name", cookie.name);
            entry.addProperty("value", cookie.value);
            entry.addProperty("secure", cookie.secure);
            array.add(entry);
        }
        root.add("cookies", array);
        return GSON.toJson(root);
    }

    static CookieStore deserialize(String serialized) {
        CookieStore store = new CookieStore();
        if (StringUtils.isBlank(serialized)) {
            return store;
        }

        try {
            JsonElement rootElement = new JsonParser().parse(serialized);
            if (!rootElement.isJsonObject()) {
                return store;
            }
            JsonObject root = rootElement.getAsJsonObject();

            if (root.has("cookies") && root.get("cookies").isJsonArray()) {
                for (JsonElement element : root.getAsJsonArray("cookies")) {
                    if (!element.isJsonObject()) {
                        continue;
                    }
                    JsonObject entry = element.getAsJsonObject();
                    String name = getString(entry, "name");
                    String value = getString(entry, "value");
                    if (StringUtils.isBlank(name) || StringUtils.isBlank(value)) {
                        continue;
                    }
                    store.put(
                            getString(entry, "domain"),
                            getString(entry, "path"),
                            name,
                            value,
                            entry.has("secure") && entry.get("secure").getAsBoolean()
                    );
                }
                return store;
            }

            for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                if (!entry.getValue().isJsonPrimitive()) {
                    continue;
                }
                store.put("", "/", entry.getKey(), entry.getValue().getAsString(), true);
            }
        } catch (Exception e) {
            System.err.println("[CookieStore] Failed to deserialize cookies: " + e.getMessage());
        }
        return store;
    }

    static boolean isRelevantDomain(String domain) {
        if (domain == null || domain.isEmpty()) {
            return true;
        }
        domain = domain.toLowerCase(Locale.ROOT);
        return domain.contains("live.com")
                || domain.contains("microsoftonline.com")
                || domain.contains("microsoft.com")
                || domain.contains("xboxlive.com")
                || domain.contains("minecraft.net")
                || domain.contains("mojang.com");
    }

    private static boolean sameSlot(StoredCookie left, StoredCookie right) {
        return eq(left.domain, right.domain)
                && eq(left.path, right.path)
                && eq(left.name, right.name);
    }

    private static boolean eq(String left, String right) {
        if (left == null) {
            return right == null || right.isEmpty();
        }
        return left.equals(right);
    }

    private static String getString(JsonObject object, String key) {
        if (!object.has(key) || object.get(key).isJsonNull()) {
            return "";
        }
        return object.get(key).getAsString();
    }
}
