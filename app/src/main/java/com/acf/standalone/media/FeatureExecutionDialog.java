package com.acf.standalone.media;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

public class FeatureExecutionDialog {

    public interface ExecutionResultCallback {
        void onApplyPhotoFeature(String featureId, String paramValue);
        void onApplyVideoFeature(String featureId, String paramValue);
        void onApplyAiFeature(String featureId, String promptOrPreset);
    }

    public static void show(Context ctx, AllInOneEditorCatalog.FeatureSpec spec, ExecutionResultCallback callback) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(44, 28, 44, 16);
        box.setBackgroundColor(Color.parseColor("#161B22"));

        TextView desc = new TextView(ctx);
        desc.setText("Category: " + spec.group + (spec.requiresApiKey ? " • BYOK Cloud AI" : " • Free Offline Engine"));
        desc.setTextColor(Color.parseColor("#8B949E"));
        desc.setTextSize(12f);
        desc.setPadding(0, 0, 0, 20);
        box.addView(desc);

        final SeekBar[] seekRef = new SeekBar[1];
        final Spinner[] spinRef = new Spinner[1];
        final EditText[] textRef = new EditText[1];

        if ("SLIDER".equals(spec.controlType)) {
            int initVal = 50;
            try { initVal = Math.max(0, Math.min(100, Integer.parseInt(spec.defaultParam))); } catch (Exception ignored) {}
            TextView valLabel = new TextView(ctx);
            valLabel.setText("Intensity / Value: " + initVal + "%");
            valLabel.setTextColor(Color.WHITE);
            valLabel.setTypeface(Typeface.DEFAULT_BOLD);
            box.addView(valLabel);

            SeekBar sb = new SeekBar(ctx);
            sb.setMax(100);
            sb.setProgress(initVal);
            sb.setPadding(0, 16, 0, 16);
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                    valLabel.setText("Intensity / Value: " + p + "%");
                }
                @Override public void onStartTrackingTouch(SeekBar s) {}
                @Override public void onStopTrackingTouch(SeekBar s) {}
            });
            seekRef[0] = sb;
            box.addView(sb);
        } else if ("SELECTOR".equals(spec.controlType)) {
            String[] options = spec.defaultParam.split("\\|");
            Spinner sp = new Spinner(ctx);
            ArrayAdapter<String> adapter = new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, options);
            sp.setAdapter(adapter);
            spinRef[0] = sp;
            box.addView(sp);
        } else if ("TEXT".equals(spec.controlType) || "AI_PROMPT".equals(spec.controlType)) {
            EditText et = new EditText(ctx);
            et.setText(spec.defaultParam);
            et.setTextColor(Color.WHITE);
            et.setHint("Enter text or AI prompt...");
            et.setHintTextColor(Color.GRAY);
            textRef[0] = et;
            box.addView(et);
        } else {
            TextView readyMsg = new TextView(ctx);
            readyMsg.setText("Ready to launch: " + spec.defaultParam);
            readyMsg.setTextColor(Color.parseColor("#58A6FF"));
            box.addView(readyMsg);
        }

        new AlertDialog.Builder(ctx)
            .setTitle(spec.name)
            .setView(box)
            .setPositiveButton("Apply & Open Studio", (d, w) -> {
                String finalVal = spec.defaultParam;
                if (seekRef[0] != null) finalVal = String.valueOf(seekRef[0].getProgress());
                else if (spinRef[0] != null && spinRef[0].getSelectedItem() != null) finalVal = spinRef[0].getSelectedItem().toString();
                else if (textRef[0] != null) finalVal = textRef[0].getText().toString().trim();

                // Persist active tool parameter so Photo/Video/AI screen loads it immediately
                SharedPreferences sp = ctx.getSharedPreferences("nexora_active_tool_state", Context.MODE_PRIVATE);
                sp.edit()
                    .putString("last_feature_id", spec.id)
                    .putString("last_feature_name", spec.name)
                    .putString("last_feature_param", finalVal)
                    .apply();

                if (spec.zone == AllInOneEditorCatalog.Zone.FREE_PHOTO_STUDIO) {
                    callback.onApplyPhotoFeature(spec.id, finalVal);
                } else if (spec.zone == AllInOneEditorCatalog.Zone.FREE_VIDEO_AUDIO_STUDIO) {
                    callback.onApplyVideoFeature(spec.id, finalVal);
                } else {
                    callback.onApplyAiFeature(spec.id, finalVal);
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }
}
