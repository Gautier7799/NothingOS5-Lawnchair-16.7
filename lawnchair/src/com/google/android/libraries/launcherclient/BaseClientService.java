package com.google.android.libraries.launcherclient;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.util.Log;
import app.lawnchair.FeedBridge;

public class BaseClientService implements ServiceConnection {
    private boolean mConnected;
    private boolean mDirectConnection;
    private final Context mContext;
    private final int mFlags;
    private final ServiceConnection mBridge;

    BaseClientService(Context context, int flags) {
        mContext = context;
        mFlags = flags;
        mBridge = FeedBridge.useBridge(context)
                ? new LauncherClientBridge(this, flags)
                : this;
    }

    public final boolean connect() {
        if (!mConnected) {
            boolean proxy = FeedBridge.useBridge(mContext) && !mDirectConnection;
            Intent intent = LauncherClient.getIntent(mContext, proxy);
            mConnected = bind(intent);
            if (!mConnected && proxy) {
                Intent official = LauncherClient.getIntent(mContext, false);
                if (!official.getPackage().equals(intent.getPackage())) {
                    Log.w("LauncherClient", "No overlay service for " + intent.getPackage()
                            + ", retrying " + official.getPackage());
                    mConnected = bind(official);
                }
            }
            if (mConnected) {
                Log.i("LauncherClient", "Bound overlay service " + intent.getPackage());
            } else {
                Log.w("LauncherClient", "Overlay service refused the connection: " + intent);
            }
        }
        return mConnected;
    }

    public final void setDirectConnection(boolean direct) {
        mDirectConnection = direct;
    }

    public final boolean isDirectConnection() {
        return mDirectConnection;
    }

    private boolean bind(Intent intent) {
        try {
            return mContext.bindService(intent, mBridge, mFlags);
        } catch (Throwable e) {
            String target = intent.getPackage();
            Log.e("LauncherClient", "Unable to connect to " + target, e);
            return false;
        }
    }

    public final void disconnect() {
        if (mConnected) {
            mContext.unbindService(mBridge);
            mConnected = false;
        }
    }

    @Override
    public void onServiceConnected(ComponentName name, IBinder service) {
    }

    @Override
    public void onServiceDisconnected(ComponentName name) {
    }
}
