package me.ksyz.accountmanager.auth;

public enum AccountType {
    CRACKED,
  /** @deprecated Use {@link #MICROSOFT} — kept for older saved accounts. */
    PREMIUM,
    MICROSOFT,
    TOKEN,
    REFRESH,
    COOKIE
}
