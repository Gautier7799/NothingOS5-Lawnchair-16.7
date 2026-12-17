package com.google.android.libraries.launcherclient;

import android.content.Intent;

/** Optional callback for validated provider link relays. */
public interface ILaunchIntentRelayCallback {
    boolean onLaunchIntentRelay(Intent intent);
}
