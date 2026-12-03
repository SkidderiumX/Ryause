package me.ksyz.accountmanager.auth;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import me.ksyz.accountmanager.AccountManager;
import me.ksyz.accountmanager.gui.GuiAccountManager;
import me.ksyz.accountmanager.gui.GuiCookieAuth;
import me.ksyz.accountmanager.utils.Notification;
import me.ksyz.accountmanager.utils.SSLUtil;
import me.ksyz.accountmanager.utils.TextFormatting;
import net.minecraft.util.Session;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.conn.socket.LayeredConnectionSocketFactory;
import org.apache.http.conn.ssl.BrowserCompatHostnameVerifier;
import org.apache.http.conn.ssl.SSLConnectionSocketFactory;
import org.apache.http.conn.ssl.X509HostnameVerifier;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;

import javax.net.ssl.SSLSocketFactory;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CookieAuth {
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(4);
    private static final Gson GSON = new Gson();
    private static final RequestConfig REQUEST_CONFIG = RequestConfig.custom()
            .setConnectionRequestTimeout(30000)
            .setConnectTimeout(30000)
            .setSocketTimeout(30000)
            .build();

    private static final List<String> COOKIE_ORDER_JSHP = Arrays.asList(
            "__Host-MSAAUTH", "__Host-MSAAUTHP",
            "JSHP", "JSH",
            "MSPAuth", "MSPBack", "MSPProf", "MSPRequ", "MSPSoftVis", "MSPOK",
            "MSPShared", "MSPPre", "MSPCID", "MSPOAuthVis",
            "AMCSecAuth", "NAP", "ANON", "OParams", "PPLState", "WLSSC", "uaid", "pres", "LOpt"
    );

    private static final List<String> COOKIE_ORDER_JSH = Arrays.asList(
            "__Host-MSAAUTH", "__Host-MSAAUTHP",
            "JSH", "JSHP",
            "MSPAuth", "MSPBack", "MSPProf", "MSPRequ", "MSPSoftVis", "MSPOK",
            "MSPShared", "MSPPre", "MSPCID", "MSPOAuthVis",
            "AMCSecAuth", "NAP", "ANON", "OParams", "PPLState", "WLSSC", "uaid", "pres", "LOpt"
    );

    private static final String OAUTH_URL_SISU =
            "https://login.live.com/oauth20_authorize.srf"
                    + "?redirect_uri=https://sisu.xboxlive.com/connect/oauth/XboxLive"
                    + "&response_type=token"
                    + "&client_id=000000004420578E"
                    + "&scope=XboxLive.Signin%20XboxLive.offline_access"
                    + "&prompt=none";

    private static final String OAUTH_URL_DESKTOP =
            "https://login.live.com/oauth20_authorize.srf"
                    + "?client_id=00000000402b5328"
                    + "&redirect_uri=https%3A%2F%2Flogin.live.com%2Foauth20_desktop.srf"
                    + "&response_type=token"
                    + "&scope=service%3A%3Auser.auth.xboxlive.com%3A%3AMBI_SSL"
                    + "&prompt=none";

    public static CompletableFuture<Boolean> addAccountFromCookieFile(File cookieFile, GuiCookieAuth gui) {
        CompletableFuture<Boolean> future = new CompletableFuture<Boolean>();
        EXECUTOR.execute(() -> {
            try {
                gui.setStatus("&fReading cookie file...&r");
                CookieStore cookieStore = parseCookieFile(cookieFile);
                if (cookieStore.isEmpty()) {
                    gui.setStatus("&cNo valid Microsoft cookies found in file&r");
                    future.complete(false);
                    return;
                }
                if (!cookieStore.hasRequiredAuthCookies()) {
                    gui.setStatus("&cMissing auth cookies (need __Host-MSAAUTH, JSH, or JSHP)&r");
                    future.complete(false);
                    return;
                }
                gui.setStatus("&fAuthenticating with Microsoft...&r");
                authenticateWithCookies(cookieStore, gui).whenComplete((result, ex) -> {
                    if (ex != null) {
                        System.err.println("[CookieAuth] Authentication failed: " + ex.getMessage());
                        ex.printStackTrace();
                        gui.setStatus("&cAuthentication failed: " + ex.getMessage() + "&r");
                        future.complete(false);
                    } else {
                        future.complete(result);
                    }
                });
            } catch (Exception e) {
                gui.setStatus("&cError processing cookie file: " + e.getMessage() + "&r");
                e.printStackTrace();
                future.complete(false);
            }
        });
        return future;
    }

    private static CookieStore parseCookieFile(File cookieFile) throws IOException {
        String content = readFile(cookieFile);
        if (content.trim().isEmpty()) {
            return new CookieStore();
        }

        if (content.trim().startsWith("[")) {
            return parseJsonCookies(content);
        }

        CookieStore cookies = parseNetscapeCookies(content);
        if (!cookies.isEmpty()) {
            return cookies;
        }

        return parseLooseCookies(content);
    }

    private static String readFile(File cookieFile) throws IOException {
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new FileInputStream(cookieFile), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line).append('\n');
            }
        }
        return builder.toString();
    }

    private static CookieStore parseJsonCookies(String content) {
        CookieStore store = new CookieStore();
        try {
            JsonElement root = new JsonParser().parse(content);
            JsonArray array;
            if (root.isJsonArray()) {
                array = root.getAsJsonArray();
            } else if (root.isJsonObject() && root.getAsJsonObject().has("cookies")) {
                array = root.getAsJsonObject().getAsJsonArray("cookies");
            } else {
                return store;
            }

            for (JsonElement element : array) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject obj = element.getAsJsonObject();
                if (!obj.has("name") || !obj.has("value")) {
                    continue;
                }
                if (obj.has("expirationDate")) {
                    double expiration = obj.get("expirationDate").getAsDouble();
                    if (expiration > 0 && expiration < System.currentTimeMillis() / 1000.0) {
                        continue;
                    }
                }
                String domain = "";
                if (obj.has("domain")) {
                    domain = obj.get("domain").getAsString();
                } else if (obj.has("host")) {
                    domain = obj.get("host").getAsString();
                }
                String path = obj.has("path") ? obj.get("path").getAsString() : "/";
                String name = obj.get("name").getAsString().trim();
                String value = obj.get("value").getAsString().trim();
                boolean secure = !obj.has("secure") || obj.get("secure").getAsBoolean();
                if (!CookieStore.isRelevantDomain(domain) || value.isEmpty()) {
                    continue;
                }
                store.put(domain, path, name, value, secure);
            }
        } catch (Exception e) {
            System.err.println("[CookieAuth] Failed to parse JSON cookies: " + e.getMessage());
        }
        return store;
    }

    private static CookieStore parseNetscapeCookies(String content) {
        CookieStore store = new CookieStore();
        for (String line : content.split("\\r?\\n")) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }

            String[] parts = line.split("\t", 7);
            if (parts.length < 7) {
                continue;
            }

            String domain = parts[0].trim();
            String path = parts[2].trim();
            String name = parts[5].trim();
            String value = parts[6].trim();
            boolean secure = "TRUE".equalsIgnoreCase(parts[3].trim());
            if (!CookieStore.isRelevantDomain(domain) || value.isEmpty()) {
                continue;
            }
            store.put(domain, path, name, value, secure);
        }
        return store;
    }

    private static CookieStore parseLooseCookies(String content) {
        CookieStore store = new CookieStore();
        String normalized = content.replace("\n", "").replace("\r", "");

        for (String segment : normalized.split(";")) {
            segment = segment.trim();
            if (!segment.contains("=")) {
                continue;
            }
            int equals = segment.indexOf('=');
            String name = segment.substring(0, equals).trim();
            String value = segment.substring(equals + 1).trim();
            if (value.isEmpty()) {
                continue;
            }
            store.put("", "/", name, value, true);
        }

        if (store.isEmpty()) {
            for (String line : content.split("\\r?\\n")) {
                line = line.trim();
                if (!line.contains("=")) {
                    continue;
                }
                int equals = line.indexOf('=');
                String name = line.substring(0, equals).trim();
                String value = line.substring(equals + 1).trim();
                if (value.isEmpty()) {
                    continue;
                }
                store.put("", "/", name, value, true);
            }
        }

        return store;
    }

    public static String serializeCookies(CookieStore store) {
        return store.serialize();
    }

    public static CookieStore deserializeCookieStore(String serialized) {
        return CookieStore.deserialize(serialized);
    }

    public static CompletableFuture<Account> loginWithStoredCookies(String serializedCookies, Executor executor) {
        CookieStore store = deserializeCookieStore(serializedCookies);
        if (store.isEmpty()) {
            CompletableFuture<Account> failed = new CompletableFuture<Account>();
            failed.completeExceptionally(new IOException("No saved cookie data"));
            return failed;
        }
        return loginWithCookies(store, executor);
    }

    public static CompletableFuture<Account> loginWithCookies(CookieStore store, Executor executor) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return authenticateWithStore(store);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }, executor);
    }

    private static Account authenticateWithStore(CookieStore store) throws Exception {
        Exception lastError = null;

        try {
            String msAccessToken = getMicrosoftAccessToken(store);
            if (msAccessToken != null) {
                return finishMicrosoftTokenLogin(store, msAccessToken);
            }
        } catch (Exception e) {
            lastError = e;
            System.err.println("[CookieAuth] Xbox OAuth login failed: " + e.getMessage());
        }

        try {
            String mcAccessToken = MinecraftNetAuth.loginForMinecraftToken(store);
            if (mcAccessToken != null) {
                return finishMinecraftTokenLogin(store, mcAccessToken);
            }
        } catch (Exception e) {
            lastError = e;
            System.err.println("[CookieAuth] minecraft.net fallback failed: " + e.getMessage());
        }

        if (lastError != null) {
            throw lastError;
        }
        throw new IOException("Failed to authenticate with cookies (cookies may be expired)");
    }

    private static String getMicrosoftAccessToken(CookieStore store) throws Exception {
        CookieHttpClient client = new CookieHttpClient(store);
        Exception lastError = null;

        String[] oauthUrls = {OAUTH_URL_SISU, OAUTH_URL_DESKTOP};
        List<List<String>> orderings = new ArrayList<List<String>>();
        orderings.add(COOKIE_ORDER_JSHP);
        orderings.add(COOKIE_ORDER_JSH);

        for (String oauthUrl : oauthUrls) {
            for (List<String> ordering : orderings) {
                try {
                    String token = client.followOAuthRedirects(oauthUrl, 12, ordering);
                    if (token != null) {
                        return token;
                    }
                } catch (Exception e) {
                    lastError = e;
                }
            }
        }

        if (lastError != null) {
            throw lastError;
        }
        return null;
    }

    private static Account finishMicrosoftTokenLogin(CookieStore store, String msAccessToken) throws Exception {
        Map<String, String> xbl = acquireXboxLiveToken(msAccessToken);
        String xstsToken = acquireXstsToken(xbl.get("Token"));
        String xblToken = "XBL3.0 x=" + xbl.get("uhs") + ";" + xstsToken;

        McResponse mcResponse = postMinecraftLogin(xblToken);
        if (mcResponse == null || mcResponse.access_token == null) {
            throw new IOException("Failed to get Minecraft access token");
        }

        ProfileResponse profile = getMinecraftProfile(mcResponse.access_token);
        if (profile == null || profile.name == null) {
            throw new IOException("Failed to get Minecraft profile");
        }

        return new Account(
                store.serialize(),
                mcResponse.access_token,
                profile.name,
                profile.id,
                0L,
                AccountType.COOKIE
        );
    }

    private static Account finishMinecraftTokenLogin(CookieStore store, String mcAccessToken) throws Exception {
        ProfileResponse profile = getMinecraftProfile(mcAccessToken);
        if (profile == null || profile.name == null) {
            throw new IOException("Failed to get Minecraft profile");
        }

        return new Account(
                store.serialize(),
                mcAccessToken,
                profile.name,
                profile.id,
                0L,
                AccountType.COOKIE
        );
    }

    private static CompletableFuture<Boolean> authenticateWithCookies(CookieStore store, GuiCookieAuth gui) {
        gui.setStatus("&fAuthenticating with cookies...&r");
        return loginWithCookies(store, EXECUTOR)
                .thenApply(account -> {
                    Session session = new Session(
                            account.getUsername(),
                            account.getUuid(),
                            account.getAccessToken(),
                            "mojang"
                    );
                    AccountManager.accounts.add(account);
                    AccountManager.save();
                    SessionManager.set(session);
                    gui.setStatus("&aSuccessfully logged in as " + session.getUsername() + "&r");
                    return true;
                })
                .exceptionally(error -> {
                    Throwable cause = error.getCause() != null ? error.getCause() : error;
                    System.err.println("[CookieAuth] Authentication failed: " + cause.getMessage());
                    cause.printStackTrace();
                    gui.setStatus("&cAuthentication failed: " + cause.getMessage() + "&r");
                    return false;
                });
    }


    private static Map<String, String> acquireXboxLiveToken(String accessToken) throws Exception {
        Exception lastError = null;
        for (String ticketPrefix : new String[]{"t=", "d="}) {
            try {
                JsonObject entity = new JsonObject();
                JsonObject properties = new JsonObject();
                properties.addProperty("AuthMethod", "RPS");
                properties.addProperty("SiteName", "user.auth.xboxlive.com");
                properties.addProperty("RpsTicket", ticketPrefix + accessToken);
                entity.add("Properties", properties);
                entity.addProperty("RelyingParty", "http://auth.xboxlive.com");
                entity.addProperty("TokenType", "JWT");

                try (CloseableHttpClient client = createHttpClient()) {
                    HttpPost request = new HttpPost(URI.create("https://user.auth.xboxlive.com/user/authenticate"));
                    request.setConfig(REQUEST_CONFIG);
                    request.setHeader("Content-Type", "application/json");
                    request.setHeader("User-Agent", "Go-http-client/1.1");
                    request.setHeader("X-Xbl-Contract-Version", "0");
                    request.setEntity(new StringEntity(entity.toString(), StandardCharsets.UTF_8));

                    CloseableHttpResponse response = client.execute(request);
                    int code = response.getStatusLine().getStatusCode();
                    String body = EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
                    response.close();

                    if (code != 200) {
                        throw new IOException("Xbox Live authentication failed (" + code + "): " + body);
                    }

                    JsonObject json = new JsonParser().parse(body).getAsJsonObject();
                    Map<String, String> result = new LinkedHashMap<String, String>();
                    result.put("Token", json.get("Token").getAsString());
                    result.put("uhs", json.getAsJsonObject("DisplayClaims")
                            .getAsJsonArray("xui").get(0).getAsJsonObject()
                            .get("uhs").getAsString());
                    return result;
                }
            } catch (Exception e) {
                lastError = e;
            }
        }
        throw lastError != null ? lastError : new IOException("Xbox Live authentication failed");
    }

    private static String acquireXstsToken(String xboxToken) throws Exception {
        JsonObject entity = new JsonObject();
        JsonObject properties = new JsonObject();
        JsonArray userTokens = new JsonArray();
        userTokens.add(new JsonPrimitive(xboxToken));
        properties.addProperty("SandboxId", "RETAIL");
        properties.add("UserTokens", userTokens);
        entity.add("Properties", properties);
        entity.addProperty("RelyingParty", "rp://api.minecraftservices.com/");
        entity.addProperty("TokenType", "JWT");

        try (CloseableHttpClient client = createHttpClient()) {
            HttpPost request = new HttpPost(URI.create("https://xsts.auth.xboxlive.com/xsts/authorize"));
            request.setConfig(REQUEST_CONFIG);
            request.setHeader("Content-Type", "application/json");
            request.setHeader("User-Agent", "Go-http-client/1.1");
            request.setHeader("X-Xbl-Contract-Version", "0");
            request.setEntity(new StringEntity(entity.toString(), StandardCharsets.UTF_8));

            CloseableHttpResponse response = client.execute(request);
            int code = response.getStatusLine().getStatusCode();
            String body = EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
            response.close();

            if (code != 200) {
                throw new IOException("XSTS authentication failed (" + code + "): " + body);
            }

            JsonObject json = new JsonParser().parse(body).getAsJsonObject();
            if (json.has("XErr")) {
                throw new IOException("XSTS error: " + json.get("XErr").getAsString());
            }
            return json.get("Token").getAsString();
        }
    }

    public static McResponse postMinecraftLogin(String xblToken) throws Exception {
        GuiAccountManager.notification = new Notification(TextFormatting.translate("&7Logging into Minecraft services..."), 5000L);
        String payload = "{\"identityToken\":\"" + xblToken + "\",\"ensureLegacyEnabled\":true}";

        try (CloseableHttpClient client = createHttpClient()) {
            HttpPost request = new HttpPost(URI.create("https://api.minecraftservices.com/authentication/login_with_xbox"));
            request.setConfig(REQUEST_CONFIG);
            request.setHeader("Content-Type", "application/json");
            request.setHeader("Accept", "application/json");
            request.setEntity(new StringEntity(payload, StandardCharsets.UTF_8));

            CloseableHttpResponse response = client.execute(request);
            int code = response.getStatusLine().getStatusCode();
            String body = EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
            response.close();

            if (code != 200) {
                throw new IOException("Minecraft login failed (" + code + "): " + body);
            }
            return GSON.fromJson(body, McResponse.class);
        }
    }

    public static ProfileResponse getMinecraftProfile(String accessToken) throws Exception {
        GuiAccountManager.notification = new Notification(TextFormatting.translate("&7Fetching Minecraft profile..."), 5000L);

        try (CloseableHttpClient client = createHttpClient()) {
            HttpGet request = new HttpGet(URI.create("https://api.minecraftservices.com/minecraft/profile"));
            request.setConfig(REQUEST_CONFIG);
            request.setHeader("Authorization", "Bearer " + accessToken);
            request.setHeader("Accept", "application/json");

            CloseableHttpResponse response = client.execute(request);
            int code = response.getStatusLine().getStatusCode();
            String body = EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
            response.close();

            if (code != 200) {
                throw new IOException("Minecraft profile request failed (" + code + "): " + body);
            }
            return GSON.fromJson(body, ProfileResponse.class);
        }
    }

    private static CloseableHttpClient createHttpClient() {
        try {
            SSLSocketFactory socketFactory = SSLUtil.getSSLContext().getSocketFactory();
            SSLConnectionSocketFactory sslsf = new SSLConnectionSocketFactory(
                    socketFactory,
                    new String[]{"TLSv1.2"},
                    null,
                    (X509HostnameVerifier) new BrowserCompatHostnameVerifier()
            );
            return HttpClientBuilder.create()
                    .setSSLSocketFactory((LayeredConnectionSocketFactory) sslsf)
                    .disableRedirectHandling()
                    .build();
        } catch (Exception e) {
            return HttpClients.custom().disableRedirectHandling().build();
        }
    }

    public static void shutdown() {
        EXECUTOR.shutdown();
    }

    public static class ProfileResponse {
        public String name;
        public String id;
    }

    public static class McResponse {
        public String access_token;
    }
}
