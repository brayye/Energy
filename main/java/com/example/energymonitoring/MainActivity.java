package com.example.energymonitoring;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private TextView batteryPercentageText;
    private TextView voltageText;
    private TextView currentText;
    private TextView powerText;
    private TextView batteryStatusText;
    private TextView chargingStatusText;
    private TextView weatherText;
    private TextView sunlightText;
    private ProgressBar batteryStatusBar;

    private BatteryManager batteryManager;
    private BroadcastReceiver batteryReceiver;
    private Handler handler;
    private ExecutorService executorService;
    private Runnable batteryUpdateRunnable;
    private Runnable weatherUpdateRunnable;

    private static final String WEATHER_API_KEY = "YOUR_API_KEY_HERE";
    private static final String WEATHER_API_URL =
            "https://api.openweathermap.org/data/2.5/weather?lat=40.7128&lon=-74.0060&appid=";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        // FIX: main layout must exist
        View mainView = findViewById(R.id.main);
        if (mainView != null) {
            ViewCompat.setOnApplyWindowInsetsListener(mainView, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
                return insets;
            });
        }

        initializeViews();

        // Fade in animation (kept)
        if (mainView != null) {
            Animation fadeIn = new AlphaAnimation(0f, 1f);
            fadeIn.setDuration(700);
            fadeIn.setFillAfter(true);
            mainView.startAnimation(fadeIn);
        }

        batteryManager = (BatteryManager) getSystemService(Context.BATTERY_SERVICE);
        handler = new Handler(Looper.getMainLooper());
        executorService = Executors.newSingleThreadExecutor();

        updateBatteryInfo();
        setupBatteryReceiver();
        setupPeriodicUpdates();
        fetchWeatherData();
    }

    private void initializeViews() {
        batteryPercentageText = findViewById(R.id.batteryPercentageText);
        voltageText = findViewById(R.id.voltageText);
        currentText = findViewById(R.id.currentText);
        powerText = findViewById(R.id.powerText);
        batteryStatusText = findViewById(R.id.batteryStatusText);
        chargingStatusText = findViewById(R.id.chargingStatusText);
        weatherText = findViewById(R.id.weatherText);
        sunlightText = findViewById(R.id.sunlightText);
        batteryStatusBar = findViewById(R.id.batteryStatusBar);
    }

    private void setupBatteryReceiver() {
        batteryReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                updateBatteryInfo();
            }
        };

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_POWER_CONNECTED);
        filter.addAction(Intent.ACTION_POWER_DISCONNECTED);
        registerReceiver(batteryReceiver, filter);
    }

    private void setupPeriodicUpdates() {
        batteryUpdateRunnable = new Runnable() {
            @Override
            public void run() {
                updateBatteryInfo();
                handler.postDelayed(this, 2000);
            }
        };
        handler.post(batteryUpdateRunnable);

        weatherUpdateRunnable = new Runnable() {
            @Override
            public void run() {
                fetchWeatherData();
                handler.postDelayed(this, 1800000);
            }
        };
        handler.postDelayed(weatherUpdateRunnable, 1800000);
    }

    private void updateBatteryInfo() {
        Intent batteryIntent = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (batteryIntent == null) {
            updateBatteryInfoFromManager();
            return;
        }

        int level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        int batteryPct = (int) ((level / (float) scale) * 100);

        int voltage = batteryIntent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
        double voltageVolts = voltage / 1000.0;

        int status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        boolean isCharging =
                status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL;

        int currentNow = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
        double currentAmps = Math.abs(currentNow) / 1000.0;

        double powerWatts = voltageVolts * currentAmps;

        handler.post(() -> {
            batteryPercentageText.setText(batteryPct + "%");
            batteryStatusBar.setProgress(batteryPct);
            updateBatteryStatusColor(batteryPct);

            voltageText.setText(String.format(Locale.getDefault(), "%.2f V", voltageVolts));
            currentText.setText(String.format(Locale.getDefault(), "%.2f A", currentAmps));
            powerText.setText(String.format(Locale.getDefault(), "%.2f W", powerWatts));

            if (isCharging) {
                chargingStatusText.setText(getString(R.string.charging));
                chargingStatusText.setTextColor(getColor(R.color.battery_good));
            } else {
                chargingStatusText.setText(getString(R.string.not_charging));
                chargingStatusText.setTextColor(getColor(R.color.text_secondary));
            }
        });
    }

    private void updateBatteryInfoFromManager() {
        int batteryPct = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        double voltageVolts = 3.5 + (batteryPct / 100.0) * 0.7;

        int currentNow = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
        double currentAmps = Math.abs(currentNow) / 1000.0;

        double powerWatts = voltageVolts * currentAmps;
        boolean isCharging = batteryManager.isCharging();

        handler.post(() -> {
            batteryPercentageText.setText(batteryPct + "%");
            batteryStatusBar.setProgress(batteryPct);
            updateBatteryStatusColor(batteryPct);

            voltageText.setText(String.format(Locale.getDefault(), "%.2f V", voltageVolts));
            currentText.setText(String.format(Locale.getDefault(), "%.2f A", currentAmps));
            powerText.setText(String.format(Locale.getDefault(), "%.2f W", powerWatts));

            if (isCharging) {
                chargingStatusText.setText(getString(R.string.charging));
                chargingStatusText.setTextColor(getColor(R.color.battery_good));
            } else {
                chargingStatusText.setText(getString(R.string.not_charging));
                chargingStatusText.setTextColor(getColor(R.color.text_secondary));
            }
        });
    }

    private void updateBatteryStatusColor(int batteryPct) {
        int color;
        String status;

        if (batteryPct >= 60) {
            color = getColor(R.color.battery_good);
            status = "Good";
        } else if (batteryPct >= 30) {
            color = getColor(R.color.battery_medium);
            status = "Medium";
        } else {
            color = getColor(R.color.battery_low);
            status = "Low";
        }

        batteryStatusBar.setProgressTintList(
                android.content.res.ColorStateList.valueOf(color));
        batteryStatusText.setText(status);
        batteryStatusText.setTextColor(color);
    }

    private void fetchWeatherData() {
        if (WEATHER_API_KEY.equals("YOUR_API_KEY_HERE")) {
            handler.post(() -> {
                weatherText.setText("Weather API not configured");
                sunlightText.setText("Add your OpenWeatherMap API key");
            });
            return;
        }

        executorService.execute(() -> {
            try {
                String urlString = WEATHER_API_URL + WEATHER_API_KEY;
                URL url = new URL(urlString);
                HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(5000);

                if (connection.getResponseCode() == HttpURLConnection.HTTP_OK) {
                    BufferedReader reader =
                            new BufferedReader(new InputStreamReader(connection.getInputStream()));

                    StringBuilder response = new StringBuilder();
                    String line;

                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }

                    reader.close();
                    JSONObject jsonResponse = new JSONObject(response.toString());
                    parseWeatherData(jsonResponse);
                } else {
                    handler.post(() -> {
                        weatherText.setText(getString(R.string.weather_error));
                        sunlightText.setText("API key invalid or quota exceeded");
                    });
                }

                connection.disconnect();

            } catch (Exception e) {
                handler.post(() -> {
                    weatherText.setText(getString(R.string.weather_error));
                    sunlightText.setText("Check internet connection");
                });
            }
        });
    }

    private void parseWeatherData(JSONObject json) {
        try {
            String weatherDescription =
                    json.getJSONArray("weather").getJSONObject(0).getString("description");

            int cloudCoverage = json.getJSONObject("clouds").getInt("all");
            int sunlightForecast = 100 - cloudCoverage;

            String solarImpact;
            if (sunlightForecast >= 70) {
                solarImpact = "Excellent - High solar generation expected";
            } else if (sunlightForecast >= 40) {
                solarImpact = "Moderate - Medium solar generation expected";
            } else {
                solarImpact = "Low - Limited solar generation expected";
            }

            handler.post(() -> {
                weatherText.setText(
                        weatherDescription.substring(0, 1).toUpperCase() +
                                weatherDescription.substring(1));

                sunlightText.setText(solarImpact + " (" + sunlightForecast + "% clear sky)");
            });

        } catch (Exception e) {
            handler.post(() -> {
                weatherText.setText(getString(R.string.weather_error));
                sunlightText.setText("");
            });
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (batteryReceiver != null) unregisterReceiver(batteryReceiver);
        if (handler != null) {
            handler.removeCallbacks(batteryUpdateRunnable);
            handler.removeCallbacks(weatherUpdateRunnable);
        }
        if (executorService != null) executorService.shutdown();
    }
}
