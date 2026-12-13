package com.google.android.libraries.launcherclient;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.util.Log;
import app.lawnchair.FeedBridge;

public class BaseClientService implements ServiceConnection {
    private boolean mConnected;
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
            boolean useBridge = FeedBridge.useBridge(mContext);
            android.content.Intent intent = LauncherClient.getIntent(mContext, useBridge);
            FeedLog.log("BaseClientService", "connect pkg=" + intent.getPackage()
                    + " bridge=" + useBridge + " impl=" + mBridge.getClass().getSimpleName());
            try {
                mConnected = mContext.bindService(intent, mBridge, mFlags);
                FeedLog.log("BaseClientService", "bindService=" + mConnected);
            } catch (Throwable e) {
                FeedLog.log("BaseClientService", "bindService FAILED " + e);
                Log.e("LauncherClient", "Unable to connect to overlay service", e);
            }
        }
        return mConnected;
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
