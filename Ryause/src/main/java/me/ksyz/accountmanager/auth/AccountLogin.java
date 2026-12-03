package me.ksyz.accountmanager.auth;

import me.ksyz.accountmanager.AccountManager;
import me.ksyz.accountmanager.gui.GuiAccountManager;
import me.ksyz.accountmanager.utils.Notification;
import me.ksyz.accountmanager.utils.TextFormatting;
import net.minecraft.util.Session;
import org.apache.commons.lang3.StringUtils;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public final class AccountLogin {
    private AccountLogin() {
    }

    public static CompletableFuture<Void> login(Account account, Executor executor) {
        String username = StringUtils.isBlank(account.getUsername()) ? "???" : account.getUsername();
        GuiAccountManager.notification = new Notification(
                TextFormatting.translate(String.format("&7Fetching your Minecraft profile... (%s)&r", username)),
                -1L
        );

        return MicrosoftAuth.checkAccessToken(account.getAccessToken(), executor)
                .thenCompose(check -> {
                    if (check.isValid()) {
                        applySession(account, check.getSession());
                        GuiAccountManager.notification = new Notification(
                                TextFormatting.translate(String.format("&aSuccessful login! (%s)&r", account.getUsername())),
                                5000L
                        );
                        return CompletableFuture.completedFuture(null);
                    }

                    if (check.isTransient()) {
                        CompletableFuture<Void> failed = new CompletableFuture<Void>();
                        failed.completeExceptionally(new Exception(
                                "Could not validate saved access token (network error). "
                                        + "Refresh credentials were not used: "
                                        + check.getMessage()
                        ));
                        return failed;
                    }

                    if (!hasRefreshCredentials(account)) {
                        return failed(account.getType() == AccountType.TOKEN
                                ? "Minecraft access token expired and cannot be refreshed"
                                : "Minecraft access token expired and no refresh credentials are stored");
                    }

                    return fallbackLogin(account, executor, username);
                })
                .exceptionally(error -> {
                    String message = error.getCause() != null ? error.getCause().getMessage() : error.getMessage();
                    GuiAccountManager.notification = new Notification(
                            TextFormatting.translate(String.format("&c%s (%s)&r", message, username)),
                            5000L
                    );
                    return null;
                });
    }

    private static boolean hasRefreshCredentials(Account account) {
        if (StringUtils.isBlank(account.getRefreshToken())) {
            return false;
        }

        AccountType type = account.getType();
        if (type == AccountType.PREMIUM) {
            type = AccountType.MICROSOFT;
        }

        return type == AccountType.COOKIE
                || type == AccountType.REFRESH
                || type == AccountType.MICROSOFT;
    }

    private static CompletableFuture<Void> fallbackLogin(Account account, Executor executor, String username) {
        AccountType type = account.getType();
        if (type == AccountType.PREMIUM) {
            type = AccountType.MICROSOFT;
        }

        switch (type) {
            case COOKIE:
                if (StringUtils.isBlank(account.getRefreshToken())) {
                    return failed("No saved cookies for this account");
                }
                GuiAccountManager.notification = new Notification(
                        TextFormatting.translate(String.format("&7Re-authenticating with cookies... (%s)&r", username)),
                        -1L
                );
                return CookieAuth.loginWithStoredCookies(account.getRefreshToken(), executor)
                        .thenAccept(refreshed -> mergeRefreshedAccount(account, refreshed));

            case REFRESH:
                if (StringUtils.isBlank(account.getRefreshToken())) {
                    return failed("No saved refresh token for this account");
                }
                GuiAccountManager.notification = new Notification(
                        TextFormatting.translate(String.format("&7Refreshing Microsoft tokens... (%s)&r", username)),
                        -1L
                );
                return RefreshTokenAuth.authenticate(account.getRefreshToken(), executor)
                        .thenAccept(refreshed -> mergeRefreshedAccount(account, refreshed));

            case MICROSOFT:
                if (StringUtils.isBlank(account.getRefreshToken())) {
                    return failed("No saved Microsoft refresh token for this account");
                }
                return microsoftOAuthFallback(account, executor, username);

            case TOKEN:
                return failed("Minecraft access token expired and cannot be refreshed");

            default:
                return failed("Unsupported account type for login");
        }
    }

    private static CompletableFuture<Void> microsoftOAuthFallback(Account account, Executor executor, String username) {
        GuiAccountManager.notification = new Notification(
                TextFormatting.translate(String.format("&7Refreshing Microsoft access tokens... (%s)&r", username)),
                -1L
        );

        return MicrosoftAuth.refreshMSAccessTokens(account.getRefreshToken(), executor)
                .thenComposeAsync(msAccessTokens -> {
                    final String updatedRefresh = StringUtils.isNotBlank(msAccessTokens.get("refresh_token"))
                            ? msAccessTokens.get("refresh_token")
                            : account.getRefreshToken();

                    GuiAccountManager.notification = new Notification(
                            TextFormatting.translate(String.format("&7Acquiring Xbox access token... (%s)&r", username)),
                            -1L
                    );
                    return MicrosoftAuth.acquireXboxAccessToken(msAccessTokens.get("access_token"), executor)
                            .thenComposeAsync(xboxAccessToken -> {
                                GuiAccountManager.notification = new Notification(
                                        TextFormatting.translate(String.format("&7Acquiring Xbox XSTS token... (%s)&r", username)),
                                        -1L
                                );
                                return MicrosoftAuth.acquireXboxXstsToken(xboxAccessToken, executor);
                            }, executor)
                            .thenComposeAsync(xboxXstsData -> {
                                GuiAccountManager.notification = new Notification(
                                        TextFormatting.translate(String.format("&7Acquiring Minecraft access token... (%s)&r", username)),
                                        -1L
                                );
                                return MicrosoftAuth.acquireMCAccessToken(
                                        xboxXstsData.get("Token"),
                                        xboxXstsData.get("uhs"),
                                        executor
                                );
                            }, executor)
                            .thenComposeAsync(mcToken -> {
                                GuiAccountManager.notification = new Notification(
                                        TextFormatting.translate(String.format("&7Fetching your Minecraft profile... (%s)&r", username)),
                                        -1L
                                );
                                return MicrosoftAuth.login(mcToken, executor)
                                        .thenApply(session -> new Account(
                                                updatedRefresh,
                                                mcToken,
                                                session.getUsername(),
                                                session.getPlayerID(),
                                                account.getUnban(),
                                                AccountType.MICROSOFT
                                        ));
                            }, executor);
                }, executor)
                .thenAccept(refreshed -> mergeRefreshedAccount(account, refreshed));
    }

    private static void mergeRefreshedAccount(Account account, Account refreshed) {
        if (StringUtils.isNotBlank(refreshed.getRefreshToken())) {
            account.setRefreshToken(refreshed.getRefreshToken());
        }
        account.setAccessToken(refreshed.getAccessToken());
        account.setUsername(refreshed.getUsername());
        account.setUuid(refreshed.getUuid());
        account.setType(refreshed.getType());
        Session session = new Session(
                refreshed.getUsername(),
                refreshed.getUuid(),
                refreshed.getAccessToken(),
                "mojang"
        );
        SessionManager.set(session);
        AccountManager.save();
        GuiAccountManager.notification = new Notification(
                TextFormatting.translate(String.format("&aSuccessful login! (%s)&r", account.getUsername())),
                5000L
        );
    }

    /**
     * Applies a validated session. Refresh token / cookies are intentionally left unchanged.
     */
    private static void applySession(Account account, Session session) {
        account.setUsername(session.getUsername());
        account.setUuid(session.getPlayerID());
        account.setAccessToken(session.getToken());
        SessionManager.set(session);
        AccountManager.save();
    }

    private static CompletableFuture<Void> failed(String message) {
        return CompletableFuture.supplyAsync(() -> {
            throw new RuntimeException(message);
        });
    }
}
