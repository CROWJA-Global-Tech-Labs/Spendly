package com.crowja.catatkeu;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;

/**
 * Policy-friendly interstitial loader. Session gate + 60s frequency cap, fails silently.
 */
public final class AdGate {
    public static final String TEST_INTERSTITIAL_UNIT =
            "ca-app-pub-3940256099942544/1033173712";

    private static final String PREFS = "ads_prefs";
    private static final String KEY_LAST_SHOWN = "last_interstitial_ms";
    private static final long MIN_INTERVAL_MS = 60_000L;

    private final Activity activity;
    private final String unitId;
    private InterstitialAd ad;
    private int actionCount = 0;

    public AdGate(@NonNull Activity activity, @NonNull String unitId) {
        this.activity = activity;
        this.unitId = unitId;
    }

    public void preload() {
        InterstitialAd.load(activity, unitId, new AdRequest.Builder().build(),
                new InterstitialAdLoadCallback() {
                    @Override public void onAdLoaded(@NonNull InterstitialAd loaded) { ad = loaded; }
                    @Override public void onAdFailedToLoad(@NonNull LoadAdError e) { ad = null; }
                });
    }

    public boolean maybeShow() {
        actionCount++;
        if (actionCount < 2) return false;
        if (ad == null) return false;
        SharedPreferences p = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long last = p.getLong(KEY_LAST_SHOWN, 0L);
        long now = System.currentTimeMillis();
        if (now - last < MIN_INTERVAL_MS) return false;
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override public void onAdDismissedFullScreenContent() { ad = null; preload(); }
        });
        p.edit().putLong(KEY_LAST_SHOWN, now).apply();
        ad.show(activity);
        return true;
    }
}
