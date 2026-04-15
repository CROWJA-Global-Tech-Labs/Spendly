package com.crowja.catatkeu;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.crowja.catatkeu.databinding.ActivityMainBinding;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.RequestConfiguration;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.NumberFormat;
import java.util.Collections;
import java.util.Locale;

/**
 * CatatKeu — minimal income/expense tracker.
 * Entries persist as JSON in SharedPreferences.
 * Interstitial fires on every 3rd save, gated by {@link AdGate}.
 */
public class MainActivity extends AppCompatActivity {

    private static final String PREFS = "catatkeu";
    private static final String KEY_ENTRIES = "entries";

    private ActivityMainBinding binding;
    private AdGate adGate;
    private int saveCount = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.toolbar);

        MobileAds.setRequestConfiguration(
                new RequestConfiguration.Builder()
                        .setTestDeviceIds(Collections.singletonList(AdRequest.DEVICE_ID_EMULATOR))
                        .build());
        MobileAds.initialize(this, s -> {});
        binding.adView.loadAd(new AdRequest.Builder().build());

        adGate = new AdGate(this, AdGate.TEST_INTERSTITIAL_UNIT);
        adGate.preload();

        binding.btnIncome.setOnClickListener(v -> addEntry(true));
        binding.btnAdd.setOnClickListener(v -> addEntry(false));
        render();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_privacy) {
            startActivity(new Intent(this, PrivacyActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void addEntry(boolean isIncome) {
        String label = binding.etLabel.getText().toString().trim();
        if (label.isEmpty()) label = getString(isIncome ? R.string.default_income : R.string.default_expense);

        String amtStr = binding.etAmount.getText().toString().trim();
        long amount;
        try {
            amount = Long.parseLong(amtStr);
        } catch (NumberFormatException e) {
            Toast.makeText(this, R.string.enter_amount, Toast.LENGTH_SHORT).show();
            return;
        }
        long signed = isIncome ? amount : -amount;

        SharedPreferences prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_ENTRIES, "[]"));
            arr.put(new JSONObject()
                    .put("label", label)
                    .put("amount", signed)
                    .put("ts", System.currentTimeMillis()));
            prefs.edit().putString(KEY_ENTRIES, arr.toString()).apply();
        } catch (JSONException e) {
            Toast.makeText(this, R.string.save_failed, Toast.LENGTH_SHORT).show();
            return;
        }

        binding.etLabel.setText("");
        binding.etAmount.setText("");
        render();

        saveCount++;
        if (saveCount % 3 == 0) adGate.maybeShow();
    }

    private void render() {
        SharedPreferences prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long balance = 0L;
        StringBuilder rows = new StringBuilder();
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_ENTRIES, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                balance += arr.getJSONObject(i).getLong("amount");
            }
            int start = Math.max(0, arr.length() - 20);
            for (int i = arr.length() - 1; i >= start; i--) {
                JSONObject o = arr.getJSONObject(i);
                long amt = o.getLong("amount");
                String sign = amt >= 0 ? "+" : "−";
                rows.append(sign).append(' ').append(fmt(Math.abs(amt)))
                        .append("   ").append(o.getString("label")).append('\n');
            }
        } catch (JSONException ignored) {}

        binding.tvBalance.setText(fmt(balance));
        binding.tvEntries.setText(rows.length() == 0
                ? getString(R.string.no_entries)
                : rows.toString());
    }

    private String fmt(long v) {
        return NumberFormat.getCurrencyInstance(Locale.getDefault()).format(v);
    }
}
