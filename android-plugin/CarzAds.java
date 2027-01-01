package com.mux.carz.ads;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.os.Build;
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

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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

    /**
     * Why Android last ended the game, if it was not on purpose: "time|text", or "".
     * Android keeps this itself (Android 11 and later); nothing is sent anywhere.
     */
    @UsedByGodot
    public String lastExit() {
        Activity activity = getActivity();
        if (activity == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return "";
        ActivityManager manager = (ActivityManager) activity.getSystemService(Context.ACTIVITY_SERVICE);
        for (ApplicationExitInfo info : manager.getHistoricalProcessExitReasons(activity.getPackageName(), 0, 8)) {
            if (!activity.getPackageName().equals(info.getProcessName())) continue;
            int reason = info.getReason();
            boolean failed = reason == ApplicationExitInfo.REASON_CRASH
                    || reason == ApplicationExitInfo.REASON_CRASH_NATIVE
                    || reason == ApplicationExitInfo.REASON_ANR
                    || reason == ApplicationExitInfo.REASON_INITIALIZATION_FAILURE;
            // A kill counts only if the game was on screen at the time.
            boolean killed = (reason == ApplicationExitInfo.REASON_LOW_MEMORY
                    || reason == ApplicationExitInfo.REASON_SIGNALED
                    || reason == ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE)
                    && info.getImportance() <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE;
            if (!failed && !killed) continue;
            return info.getTimestamp() + "|reason=" + reason + " status=" + info.getStatus()
                    + " importance=" + info.getImportance() + " rss=" + info.getRss() / 1024 + "MB"
                    + "\nandroid=" + Build.VERSION.SDK_INT + " " + Build.MANUFACTURER + " " + Build.MODEL
                    + "\n" + info.getDescription() + trace(info);
        }
        return "";
    }

    /** The library names and signal in a crash trace (a binary record for native crashes). */
    private String trace(ApplicationExitInfo info) {
        try (InputStream in = info.getTraceInputStream()) {
            if (in == null) return "";
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0 && bytes.size() < 512 * 1024; ) bytes.write(buffer, 0, n);
            Matcher found = Pattern.compile("[ -~]{4,160}")
                    .matcher(new String(bytes.toByteArray(), StandardCharsets.ISO_8859_1));
            Set<String> lines = new LinkedHashSet<>();
            while (lines.size() < 25 && found.find()) {
                String s = found.group();
                if (s.contains(".so") || s.contains("SIG") || s.contains("Exception") || s.startsWith("  at ")) lines.add(s);
            }
            return lines.isEmpty() ? "" : "\n" + String.join("\n", lines);
        } catch (Exception e) {
            Log.w(TAG, "trace: " + e.getMessage());
            return "";
        }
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
