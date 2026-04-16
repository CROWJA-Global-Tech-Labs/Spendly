package com.crowja.catatkeu;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.crowja.catatkeu.databinding.ActivityMainBinding;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.RequestConfiguration;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.Locale;

/**
 * Spendly — income/expense tracker with categories + period summaries.
 * Adds to the prior MVP:
 *   - Category chip (Food / Transport / Bills / Shopping / Other)
 *   - Today and This-Month summary totals
 *   - Card-based transaction rows (vs. monospace text list)
 * Persists entries as JSON in SharedPreferences. Interstitial gated by {@link AdGate}
 * and additionally only attempted every 3rd save.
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

        MobileAds.setRequestConfiguration(new RequestConfiguration.Builder()
                .setTestDeviceIds(Collections.singletonList(AdRequest.DEVICE_ID_EMULATOR))
                .build());
        MobileAds.initialize(this, s -> {});
        binding.adView.loadAd(new AdRequest.Builder().build());

        adGate = new AdGate(this, AdGate.TEST_INTERSTITIAL_UNIT);
        adGate.preload();

        binding.btnIncome.setOnClickListener(v -> addEntry(true));
        binding.btnAdd.setOnClickListener(v -> addEntry(false));
        binding.btnUndo.setOnClickListener(v -> deleteLastEntry());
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

    private String selectedCategory() {
        int id = binding.chipGroup.getCheckedChipId();
        if (id == R.id.chipTransport) return getString(R.string.cat_transport);
        if (id == R.id.chipBills) return getString(R.string.cat_bills);
        if (id == R.id.chipShopping) return getString(R.string.cat_shopping);
        if (id == R.id.chipOther) return getString(R.string.cat_other);
        return getString(R.string.cat_food);
    }

    private void addEntry(boolean isIncome) {
        String label = binding.etLabel.getText().toString().trim();
        if (label.isEmpty()) {
            label = getString(isIncome ? R.string.default_income : R.string.default_expense);
        }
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
                    .put("category", selectedCategory())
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
        long balance = 0L, todaySum = 0L, weekSum = 0L, monthSum = 0L;

        Calendar cal = Calendar.getInstance();
        int todayY = cal.get(Calendar.YEAR);
        int todayD = cal.get(Calendar.DAY_OF_YEAR);
        int todayW = cal.get(Calendar.WEEK_OF_YEAR);
        int todayM = cal.get(Calendar.MONTH);

        binding.entriesList.removeAllViews();

        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_ENTRIES, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                long amt = o.getLong("amount");
                balance += amt;
                long ts = o.optLong("ts", 0);
                if (ts > 0) {
                    Calendar c = Calendar.getInstance();
                    c.setTimeInMillis(ts);
                    if (c.get(Calendar.YEAR) == todayY) {
                        if (c.get(Calendar.DAY_OF_YEAR) == todayD) todaySum += amt;
                        if (c.get(Calendar.WEEK_OF_YEAR) == todayW) weekSum += amt;
                        if (c.get(Calendar.MONTH) == todayM) monthSum += amt;
                    }
                }
            }
            int start = Math.max(0, arr.length() - 20);
            for (int i = arr.length() - 1; i >= start; i--) {
                binding.entriesList.addView(buildRow(arr.getJSONObject(i)));
            }
            binding.tvEmpty.setVisibility(arr.length() == 0 ? View.VISIBLE : View.GONE);
        } catch (JSONException ignored) {}

        binding.tvBalance.setText(fmt(balance));
        binding.tvToday.setText(fmt(todaySum));
        binding.tvWeek.setText(fmt(weekSum));
        binding.tvMonth.setText(fmt(monthSum));
    }

    private void deleteLastEntry() {
        SharedPreferences prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_ENTRIES, "[]"));
            if (arr.length() == 0) {
                Toast.makeText(this, R.string.no_entries_to_delete, Toast.LENGTH_SHORT).show();
                return;
            }
            arr.remove(arr.length() - 1);
            prefs.edit().putString(KEY_ENTRIES, arr.toString()).apply();
            render();
            Toast.makeText(this, R.string.entry_deleted, Toast.LENGTH_SHORT).show();
        } catch (JSONException ignored) {}
    }

    private View buildRow(JSONObject o) throws JSONException {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        row.setLayoutParams(lp);
        row.setBackground(ContextCompat.getDrawable(this, R.drawable.row_bg));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView label = new TextView(this);
        label.setText(o.optString("label"));
        label.setTextSize(15);
        label.setTextColor(ContextCompat.getColor(this, R.color.text_primary));

        TextView meta = new TextView(this);
        String cat = o.optString("category", "");
        long ts = o.optLong("ts", 0);
        String dt = ts > 0
                ? new SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(new Date(ts))
                : "";
        meta.setText(cat.isEmpty() ? dt : cat + " · " + dt);
        meta.setTextSize(11);
        meta.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));

        left.addView(label);
        left.addView(meta);
        row.addView(left);

        TextView amt = new TextView(this);
        long v = o.getLong("amount");
        amt.setText(v >= 0 ? "+ " + fmt(v) : "− " + fmt(-v));
        amt.setTextSize(15);
        amt.setTypeface(amt.getTypeface(), android.graphics.Typeface.BOLD);
        amt.setTextColor(ContextCompat.getColor(this,
                v >= 0 ? R.color.income_green : R.color.expense_red));
        row.addView(amt);

        return row;
    }

    private String fmt(long v) {
        return NumberFormat.getCurrencyInstance(Locale.getDefault()).format(v);
    }

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }
}
