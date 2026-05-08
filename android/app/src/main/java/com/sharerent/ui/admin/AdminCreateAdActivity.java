package com.sharerent.ui.admin;

import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.sharerent.R;

public class AdminCreateAdActivity extends AppCompatActivity {

    private AdminCreateAdViewModel viewModel;
    
    private EditText etTitle, etSubtitle, etCtaText, etTargetUrl, etImageUrl;
    private TextView tvPreviewTitle, tvPreviewSubtitle;
    private Button btnPreviewCta, btnSaveAd;
    private ImageView ivPreviewBg;
    private View vColorOverlay, vColorPicker, loadingOverlay;
    private SeekBar sbPriority;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_create_ad);

        viewModel = new ViewModelProvider(this).get(AdminCreateAdViewModel.class);
        
        initViews();
        setupListeners();
        observeViewModel();
    }

    private void initViews() {
        etTitle = findViewById(R.id.etTitle);
        etSubtitle = findViewById(R.id.etSubtitle);
        etCtaText = findViewById(R.id.etCtaText);
        etTargetUrl = findViewById(R.id.etTargetUrl);
        etImageUrl = findViewById(R.id.etImageUrl);
        
        tvPreviewTitle = findViewById(R.id.tvPreviewTitle);
        tvPreviewSubtitle = findViewById(R.id.tvPreviewSubtitle);
        btnPreviewCta = findViewById(R.id.btnPreviewCta);
        ivPreviewBg = findViewById(R.id.ivPreviewBg);
        vColorOverlay = findViewById(R.id.vColorOverlay);
        vColorPicker = findViewById(R.id.vColorPicker);
        loadingOverlay = findViewById(R.id.loadingOverlay);
        sbPriority = findViewById(R.id.sbPriority);
        btnSaveAd = findViewById(R.id.btnSaveAd);

        findViewById(R.id.toolbar).setOnClickListener(v -> finish());
    }

    private void setupListeners() {
        etTitle.addTextChangedListener(getSimpleTextWatcher(s -> viewModel.setTitle(s)));
        etSubtitle.addTextChangedListener(getSimpleTextWatcher(s -> viewModel.setSubtitle(s)));
        etCtaText.addTextChangedListener(getSimpleTextWatcher(s -> viewModel.setCtaText(s)));
        etTargetUrl.addTextChangedListener(getSimpleTextWatcher(s -> viewModel.setTargetUrl(s)));
        etImageUrl.addTextChangedListener(getSimpleTextWatcher(s -> viewModel.setImageUrl(s)));

        sbPriority.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                viewModel.setPriority(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        vColorPicker.setOnClickListener(v -> showColorPickerDialog());
        
        btnSaveAd.setOnClickListener(v -> viewModel.saveAd());
    }

    private void observeViewModel() {
        viewModel.getTitle().observe(this, s -> tvPreviewTitle.setText(s.isEmpty() ? "Ad Title Preview" : s));
        viewModel.getSubtitle().observe(this, s -> tvPreviewSubtitle.setText(s.isEmpty() ? "Your subtitle will appear here" : s));
        viewModel.getCtaText().observe(this, s -> btnPreviewCta.setText(s.isEmpty() ? "Learn More" : s));
        
        viewModel.getImageUrl().observe(this, url -> {
            if (url != null && !url.isEmpty() && url.startsWith("https://")) {
                Glide.with(this)
                     .load(url)
                     .placeholder(android.R.drawable.ic_menu_gallery)
                     .into(ivPreviewBg);
                ivPreviewBg.setAlpha(0.6f);
            } else {
                ivPreviewBg.setImageDrawable(null);
                ivPreviewBg.setAlpha(0f);
            }
        });

        viewModel.getBackgroundColor().observe(this, colorHex -> {
            try {
                int color = Color.parseColor(colorHex);
                vColorOverlay.setBackgroundColor(color);
                vColorPicker.setBackgroundColor(color);
            } catch (Exception e) {
                // Ignore invalid hex
            }
        });

        viewModel.getIsLoading().observe(this, loading -> {
            loadingOverlay.setVisibility(loading ? View.VISIBLE : View.GONE);
            btnSaveAd.setEnabled(!loading);
        });

        viewModel.getErrorMessage().observe(this, msg -> {
            if (msg != null) Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        });

        viewModel.getSuccess().observe(this, success -> {
            if (success) {
                Toast.makeText(this, "Ad created successfully!", Toast.LENGTH_SHORT).show();
                setResult(RESULT_OK);
                finish();
            }
        });
    }

    private void showColorPickerDialog() {
        // For premium feel, we could use a real color picker library, 
        // but for now a simple dialog with presets or HEX input works.
        String[] colors = {"#0EA5E9", "#10B981", "#F59E0B", "#EF4444", "#8B5CF6", "#EC4899"};
        new android.app.AlertDialog.Builder(this)
            .setTitle("Pick Background Color")
            .setItems(colors, (dialog, which) -> viewModel.setBackgroundColor(colors[which]))
            .show();
    }

    private TextWatcher getSimpleTextWatcher(java.util.function.Consumer<String> consumer) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                consumer.accept(s.toString());
            }
        };
    }
}
