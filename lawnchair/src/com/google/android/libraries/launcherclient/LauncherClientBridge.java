package com.google.android.libraries.launcherclient;

import android.content.ComponentName;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.os.RemoteException;

import amirz.aidlbridge.IBridge;
import amirz.aidlbridge.IBridgeCallback;

public class LauncherClientBridge extends IBridgeCallback.Stub implements ServiceConnection {
    private static final String INTERFACE_DESCRIPTOR = "amirz.aidlbridge.IBridge";

    private final BaseClientService mClientService;
    private final int mFlags;
    private ComponentName mConnectionName;

    public LauncherClientBridge(BaseClientService launcherClientService, int flags) {
        mClientService = launcherClientService;
        mFlags = flags;
    }

    @Override
    public void onServiceConnected(ComponentName name, IBinder service) {
        try {
            String descriptor = service.getInterfaceDescriptor();
            boolean isBridge = INTERFACE_DESCRIPTOR.equals(descriptor);
            FeedLog.log("LauncherClientBridge", "onServiceConnected " + name
                    + " desc=" + descriptor + " isBridge=" + isBridge);
            if (isBridge) {
                IBridge bridge = IBridge.Stub.asInterface(service);
                try {
                    bridge.bindService(this, mFlags);
                    FeedLog.log("LauncherClientBridge", "bindService(target) ok");
                } catch (RemoteException e) {
                    FeedLog.log("LauncherClientBridge", "bindService(target) FAILED " + e);
                    e.printStackTrace();
                }
            } else {
                FeedLog.log("LauncherClientBridge", "target connected");
                mClientService.onServiceConnected(name, service);
                mConnectionName = name;
            }
        } catch (RemoteException e) {
            FeedLog.log("LauncherClientBridge", "descriptor FAILED " + e);
            e.printStackTrace();
        }
    }

    @Override
    public void onServiceDisconnected(ComponentName name) {
        FeedLog.log("LauncherClientBridge", "onServiceDisconnected " + name);
        if (mConnectionName != null) {
            mClientService.onServiceDisconnected(mConnectionName);
            mConnectionName = null;
        }
    }
}
