package com.google.android.libraries.launcherclient;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

/** Ring buffer of the overlay connection lifecycle, shown by the feed diagnostics screen. */
public final class FeedLog {
    private static final int MAX_ENTRIES = 120;
    private static final ArrayDeque<String> sEntries = new ArrayDeque<>();

    private FeedLog() {
    }

    public static synchronized void log(String tag, String message) {
        String time = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date());
        sEntries.addLast(time + " " + tag + ": " + message);
        while (sEntries.size() > MAX_ENTRIES) {
            sEntries.removeFirst();
        }
    }

    public static synchronized String dump() {
        StringBuilder builder = new StringBuilder();
        for (String entry : sEntries) {
            builder.append(entry).append('\n');
        }
        return builder.toString();
    }

    public static synchronized void clear() {
        sEntries.clear();
    }
}
