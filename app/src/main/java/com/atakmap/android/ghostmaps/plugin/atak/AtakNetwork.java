package com.atakmap.android.ghostmaps.plugin.atak;

import android.content.Context;
import android.net.ConnectivityManager;

import com.atakmap.android.ghostmaps.plugin.core.port.Network;

/** The device's network, from Android's connectivity service. */
public final class AtakNetwork implements Network {

    private final Context context;

    public AtakNetwork(Context context) {
        this.context = context;
    }

    @Override
    public boolean metered() {
        try {
            ConnectivityManager cm = (ConnectivityManager) context
                    .getSystemService(Context.CONNECTIVITY_SERVICE);
            return cm != null && cm.isActiveNetworkMetered();
        } catch (RuntimeException e) {
            return false;
        }
    }
}
