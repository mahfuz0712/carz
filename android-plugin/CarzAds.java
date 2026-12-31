package com.mux.carz.ads;

import android.app.Activity;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;

import org.godotengine.godot.Godot;
import org.godotengine.godot.plugin.GodotPlugin;
import org.godotengine.godot.plugin.SignalInfo;
import org.godotengine.godot.plugin.UsedByGodot;

import java.util.Collections;
import java.util.Set;

/**
 * Rewarded ads for Carz: consent first, then the SDK, then one ad at a time.
 * Everything reaches GDScript as one signal, ad_event(name). Ad state lives on the UI thread.
 */
public class CarzAds extends GodotPlugin {
    private static final String TAG = "CarzAds";

    private RewardedAd ad;
    private boolean loading;
    private boolean showing;
    private boolean starting;
    private volatile boolean ready;

    public CarzAds(Godot godot) {
        super(godot);
    }

    @NonNull
    @Override
    public String getPluginName() {
        return "CarzAds";
    }

    @NonNull
    @Override
    public Set<SignalInfo> getPluginSignals() {
        return Collections.singleton(new SignalInfo("ad_event", String.class));
    }

    private void send(String event) {
        emitSignal("ad_event", event);
    }

    private void onUi(Runnable task) {
        Activity activity = getActivity();
        if (activity != null) activity.runOnUiThread(task);
    }

    /** Asks for consent where the law needs it, then starts the SDK. Safe to call again. */
    @UsedByGodot
    public void start() {
        onUi(() -> {
            Activity activity = getActivity();
            if (activity == null) return;
            ConsentInformation consent = UserMessagingPlatform.getConsentInformation(activity);
            consent.requestConsentInfoUpdate(activity, new ConsentRequestParameters.Builder().build(),
                    () -> UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity, error -> {
                        if (error != null) Log.w(TAG, "consent form: " + error.getMessage());
                        startSdk();
                    }),
                    error -> {
                        Log.w(TAG, "consent update: " + error.getMessage());
                        startSdk();
                    });
            // Consent given in an earlier session is enough to begin at once.
            startSdk();
        });
    }

    private void startSdk() {
        Activity activity = getActivity();
        if (activity == null || starting) return;
        if (!UserMessagingPlatform.getConsentInformation(activity).canRequestAds()) return;
        starting = true;
        new Thread(() -> MobileAds.initialize(activity.getApplicationContext(), status -> onUi(() -> {
            ready = true;
            loadNow();
        }))).start();
    }

    @UsedByGodot
    public void load() {
        onUi(this::loadNow);
    }

    private void loadNow() {
        Activity activity = getActivity();
        if (activity == null) return;
        if (!ready) {
            // Still waiting for consent or the SDK: try again to start, and say so.
            if (!starting) start();
            send("load_failed");
            return;
        }
        if (ad != null) {
            send("loaded");
            return;
        }
        if (loading || showing) return;
        loading = true;
        RewardedAd.load(activity, CarzAdsConfig.REWARDED_UNIT_ID, new AdRequest.Builder().build(),
                new RewardedAdLoadCallback() {
                    @Override
                    public void onAdLoaded(@NonNull RewardedAd loaded) {
                        loading = false;
                        ad = loaded;
                        send("loaded");
                    }

                    @Override
                    public void onAdFailedToLoad(@NonNull LoadAdError error) {
                        loading = false;
                        ad = null;
                        Log.w(TAG, "load failed: " + error.getCode() + " " + error.getMessage());
                        send("load_failed");
                    }
                });
    }

    @UsedByGodot
    public void show() {
        onUi(() -> {
            Activity activity = getActivity();
            if (activity == null || ad == null || showing) {
                send("show_failed");
                return;
            }
            RewardedAd current = ad;
            ad = null; // an ad object is shown once
            showing = true;
            final boolean[] earned = {false};
            current.setFullScreenContentCallback(new FullScreenContentCallback() {
                @Override
                public void onAdDismissedFullScreenContent() {
                    showing = false;
                    current.setFullScreenContentCallback(null);
                    send("closed");
                    loadNow();
                }

                @Override
                public void onAdFailedToShowFullScreenContent(@NonNull AdError error) {
                    showing = false;
                    current.setFullScreenContentCallback(null);
                    Log.w(TAG, "show failed: " + error.getMessage());
                    send("show_failed");
                    loadNow();
                }
            });
            current.show(activity, reward -> {
                if (!earned[0]) {
                    earned[0] = true;
                    send("reward");
                }
            });
        });
    }

    @UsedByGodot
    public boolean isPrivacyOptionsRequired() {
        Activity activity = getActivity();
        return activity != null && UserMessagingPlatform.getConsentInformation(activity).getPrivacyOptionsRequirementStatus()
                == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED;
    }

    @UsedByGodot
    public void showPrivacyOptions() {
        onUi(() -> {
            Activity activity = getActivity();
            if (activity == null) return;
            UserMessagingPlatform.showPrivacyOptionsForm(activity, error -> {
                if (error != null) Log.w(TAG, "privacy options: " + error.getMessage());
            });
        });
    }
}
