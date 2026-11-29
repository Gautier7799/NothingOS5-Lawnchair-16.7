package com.google.android.libraries.launcherclient;

/**
 * Flag arithmetic for the launcher overlay client.
 *
 * <p>Kept free of Android types so the behaviour can be exercised on the JVM.
 */
public final class OverlayClientFlags {

    /** Tells the Google app that the feed page is enabled. */
    public static final int FLAG_FEED_ENABLED = 1;

    private OverlayClientFlags() {}

    public static int withFeedEnabled(int flags, boolean enabled) {
        return enabled ? (flags | FLAG_FEED_ENABLED) : (flags & ~FLAG_FEED_ENABLED);
    }

    public static boolean isFeedEnabled(int flags) {
        return (flags & FLAG_FEED_ENABLED) != 0;
    }
}
