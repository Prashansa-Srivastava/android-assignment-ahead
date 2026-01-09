package com.example.assignment_android;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.TranslatorOptions;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.GET;
import retrofit2.http.Query;

public class MainActivity extends AppCompatActivity {
    private ImageView ivProfile;
    private TextView tvProfileName;
    Button btnSeeMore;
    Spinner languageSpinner;
    private List<String> allLanguageCodes;
    private List<MenuItem> allFilteredApps = new ArrayList<>();
    private boolean isExpanded = false;
    private NavAdapter appsAdapter;
    private RecyclerView rvApps, rvQuickLinks, rvHelpMore;
    private static final String BASE_URL = "https://demo.socialnetworking.solutions/sesapi/";
    private static final String AUTH_TOKEN = "B179086bb56c32731633335762";
    private com.google.mlkit.nl.translate.Translator currentTranslator;
    private String currentLangCode = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);


        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);

            ivProfile = findViewById(R.id.ivProfile);
            tvProfileName = findViewById(R.id.tvProfileName);
            btnSeeMore = findViewById(R.id.btnSeeMore);
            rvApps = findViewById(R.id.rvApps);
            rvQuickLinks = findViewById(R.id.rvQuickLinks);
            rvHelpMore = findViewById(R.id.rvHelpMore);
            languageSpinner = findViewById(R.id.spinnerLanguage);

            setupGoogleLanguageSpinner();

            btnSeeMore.setOnClickListener(view -> {
                isExpanded = !isExpanded;
                renderApps();
            });
            return insets;

        });

        fetchNavigationData();
    }


    private void setupGoogleLanguageSpinner() {
        allLanguageCodes = TranslateLanguage.getAllLanguages();
        List<String> languageNames = new ArrayList<>();
        int englishPosition = 0;

        for (int i = 0; i < allLanguageCodes.size(); i++) {
            String code = allLanguageCodes.get(i);
            Locale locale = new Locale(code);
            languageNames.add(locale.getDisplayName());
            if (code.equals(TranslateLanguage.ENGLISH)) englishPosition = i;
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, languageNames) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView tv = (TextView) super.getView(position, convertView, parent);
                tv.setTextSize(13); // Adjust to match the "Menu" font scale
                tv.setTextColor(android.graphics.Color.BLACK);
                tv.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
                return tv;
            }
        };

        languageSpinner.setAdapter(adapter);
        languageSpinner.setSelection(englishPosition, false);

        languageSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                performTranslation(allLanguageCodes.get(position));
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }
    private void performTranslation(String targetLanguageCode) {

        if (targetLanguageCode.equals(TranslateLanguage.ENGLISH)) {
            if (!currentLangCode.isEmpty()) {
                currentLangCode = TranslateLanguage.ENGLISH;
                recreate();
            }
            return;
        }

        if (targetLanguageCode.equals(currentLangCode)) return;

        if (currentTranslator != null) currentTranslator.close();

        TranslatorOptions options = new TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ENGLISH)
                .setTargetLanguage(targetLanguageCode)
                .build();

        currentTranslator = Translation.getClient(options);
        currentLangCode = targetLanguageCode;

        currentTranslator.downloadModelIfNeeded(new DownloadConditions.Builder().build())
                .addOnSuccessListener(unused -> translateUIElements(currentTranslator))
                .addOnFailureListener(e -> Toast.makeText(this, "Model Error", Toast.LENGTH_SHORT).show());
    }

    private void translateUIElements(com.google.mlkit.nl.translate.Translator translator) {
        ViewGroup rootLayout = findViewById(R.id.main);

        translateAllChildren(rootLayout, translator);
    }

    private void translateAllChildren(ViewGroup parent, com.google.mlkit.nl.translate.Translator translator) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);

            if (child instanceof ViewGroup) {
                translateAllChildren((ViewGroup) child, translator);
            } else if (child instanceof TextView) {
                TextView textView = (TextView) child;
                String originalText = textView.getText().toString();

                if (!originalText.isEmpty()) {
                    translateSingleView(translator, textView, originalText);
                }
            }
        }
    }

    private void translateSingleView(com.google.mlkit.nl.translate.Translator translator, TextView textView, String originalText) {
        translator.translate(originalText)
                .addOnSuccessListener(translatedText -> {
                    textView.setText(translatedText);
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("TranslationError", "Failed to translate: " + originalText);
                });
    }


    private void renderApps() {
        List<MenuItem> displayList;

        if (isExpanded) {
            displayList = allFilteredApps;
            btnSeeMore.setText("See Less");
        } else {
            int limit = Math.min(allFilteredApps.size(), 4);
            displayList = new ArrayList<>(allFilteredApps.subList(0, limit));
            btnSeeMore.setText("See More");
        }

        appsAdapter = new NavAdapter(displayList);
        rvApps.setAdapter(appsAdapter);
    }


    private void fetchNavigationData() {
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        ApiService apiService = retrofit.create(ApiService.class);

        // Fetch data using parameters: restApi=Sesapi, sesapi_platform=1
        apiService.getNavigation("Sesapi", 1, AUTH_TOKEN).enqueue(new Callback<ApiResponse>() {
            @Override
            public void onResponse(Call<ApiResponse> call, Response<ApiResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    updateUI(response.body().result);
                } else {
                    Toast.makeText(MainActivity.this, "API Error", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<ApiResponse> call, Throwable t) {
                Log.e("API_FAIL", t.getMessage());
            }
        });
    }

    private void updateUI(Result result) {
        // 1. Profile Section
        tvProfileName.setText(result.title);
        Glide.with(this).load(result.user_photo).circleCrop().into(ivProfile);

        // 2. Quick Links
        List<MenuItem> quickLinks = filterQuickLinks(result.menus);
        RecyclerView rvQuickLinks = findViewById(R.id.rvQuickLinks);
        rvQuickLinks.setAdapter(new NavAdapter(quickLinks));

        // 3. Apps Section
        allFilteredApps = filterApps(result.menus);

        renderApps();
        rvHelpMore.setAdapter(new NavAdapter(filterHelpMore(result.menus)));

        // Sign Out Section
        setupFooterActions(result.menus);
    }

    private void setupFooterActions(List<MenuItem> allMenus) {
        LinearLayout llRateUs = findViewById(R.id.llRateUs);
        ImageView ivRateUsIcon = findViewById(R.id.ivRateUsIcon);
        Button btnSignOut = findViewById(R.id.btnSignOut);

        for (MenuItem item : allMenus) {
            String label = item.label.trim();

            if (label.equalsIgnoreCase("Rate Us")) {
                Glide.with(this).load(item.icon).into(ivRateUsIcon);
                llRateUs.setOnClickListener(v -> Toast.makeText(this, "Opening Store...", Toast.LENGTH_SHORT).show());
            }

            if (label.equalsIgnoreCase("Sign Out")) {
                btnSignOut.setText(label);
                btnSignOut.setOnClickListener(v -> finish());
            }
        }
    }


    private List<MenuItem> filterHelpMore(List<MenuItem> allMenus) {
        List<MenuItem> list = new ArrayList<>();
        boolean inHelpSection = false;

        for (MenuItem item : allMenus) {
            String label = item.label.trim();
            if (item.type == 0 && label.equalsIgnoreCase("HELP & MORE")) {
                inHelpSection = true;
                continue;
            }

            if (inHelpSection && item.type == 1) {
                if (label.equalsIgnoreCase("Rate Us") || label.equalsIgnoreCase("Sign Out")) {
                    continue;
                }
                list.add(item);
            }
        }
        return list;
    }

    //Function for Messages/Notifications
    private List<MenuItem> filterQuickLinks(List<MenuItem> allMenus) {
        List<MenuItem> list = new ArrayList<>();
        if (allMenus == null) return list;
        for (MenuItem item : allMenus) {
            String label = item.label.trim();
            if (label.equalsIgnoreCase("Messages") || label.equalsIgnoreCase("Notifications")) {
                list.add(item);
            }
        }
        return list;
    }

    //Function for Apps
    private List<MenuItem> filterApps(List<MenuItem> allMenus) {
        List<MenuItem> list = new ArrayList<>();
        HashSet<String> seen = new HashSet<>();
        if (allMenus == null) return list;

        for (MenuItem item : allMenus) {
            String label = item.label.trim().toLowerCase();
            if (item.type == 1 && !label.contains("messages") && !label.contains("notifications")) {
                if (!seen.contains(label)) {
                    list.add(item);
                    seen.add(label);
                }
            }
        }
        return list;
    }
    }

    // Retrofit Interface for the provided API endpoint
    interface ApiService {
        @GET("navigation")
        Call<ApiResponse> getNavigation(
                @Query("restApi") String restApi,
                @Query("sesapi_platform") int platform,
                @Query("auth_token") String token
        );
    }
