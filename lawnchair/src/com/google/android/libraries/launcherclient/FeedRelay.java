package com.google.android.libraries.launcherclient;

/** Optional out-of-band launch relay used by patched Discover providers. */
final class FeedRelay {
    static final int TRANSACTION_LAUNCH_INTENT_RELAY = 30;
    static final String KEY_INTENT = "gdiscover_relay_intent";
    static final String KEY_OPTIONS = "gdiscover_relay_options";

    private FeedRelay() {
    }
}
