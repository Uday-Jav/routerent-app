package com.sharerent.util;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

/**
 * App-wide connectivity monitor for native Android screens.
 */
public final class NetworkMonitor {

    private static volatile NetworkMonitor instance;

    private final Context appContext;
    private final ConnectivityManager connectivityManager;
    private final MutableLiveData<Boolean> connected = new MutableLiveData<>(false);
    private boolean registered;

    private final ConnectivityManager.NetworkCallback networkCallback =
            new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(Network network) {
                    connected.postValue(true);
                }

                @Override
                public void onLost(Network network) {
                    connected.postValue(isCurrentlyConnected());
                }

                @Override
                public void onUnavailable() {
                    connected.postValue(false);
                }

                @Override
                public void onCapabilitiesChanged(Network network, NetworkCapabilities capabilities) {
                    connected.postValue(hasInternet(capabilities));
                }
            };

    private NetworkMonitor(Context context) {
        appContext = context.getApplicationContext();
        connectivityManager = (ConnectivityManager) appContext.getSystemService(Context.CONNECTIVITY_SERVICE);
        connected.setValue(isCurrentlyConnected());
        register();
    }

    public static NetworkMonitor getInstance(Context context) {
        if (instance == null) {
            synchronized (NetworkMonitor.class) {
                if (instance == null) {
                    instance = new NetworkMonitor(context);
                }
            }
        }
        return instance;
    }

    public LiveData<Boolean> getConnectionState() {
        return connected;
    }

    public boolean isCurrentlyConnected() {
        if (connectivityManager == null) {
            return false;
        }
        Network network = connectivityManager.getActiveNetwork();
        if (network == null) {
            return false;
        }
        NetworkCapabilities capabilities = connectivityManager.getNetworkCapabilities(network);
        return hasInternet(capabilities);
    }

    private boolean hasInternet(NetworkCapabilities capabilities) {
        return capabilities != null
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void register() {
        if (registered || connectivityManager == null) {
            return;
        }
        NetworkRequest request = new NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build();
        connectivityManager.registerNetworkCallback(request, networkCallback);
        registered = true;
    }
}
