/*
 * Copyright (C) 2026 toidicakhia
 *
 * This file is part of morphe-app-patches.
 *
 * morphe-app-patches is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package me.toidicakhia.extension.locket.theme;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import me.toidicakhia.extension.locket.captions.LocketHsvColorPickerView;

/** A self-contained native editor. No stock native View hierarchy is recursively restyled. */
final class LocketThemeStudioDialog extends Dialog {
    private final Activity activity;
    private final LocketThemeStore store;
    private final LinearLayout content;
    private final LinearLayout colorRows;
    private final LinearLayout savedRows;
    private final TextView enabledDetails;
    private final TextView status;
    private final ThemePreview preview;
    private final Switch enabledSwitch;
    private final java.util.List<Runnable> controlRefreshes = new java.util.ArrayList<>();
    private LocketThemePalette working;
    private boolean enabled;
    private boolean rendering;
    private boolean dirty;

    LocketThemeStudioDialog(Activity activity, LocketThemeStore store) {
        super(activity, android.R.style.Theme_Material_NoActionBar);
        this.activity = activity;
        this.store = store;
        LocketThemeStore.State state = store.getState();
        this.working = state.palette;
        this.enabled = state.enabled;
        content = new LinearLayout(activity);
        colorRows = new LinearLayout(activity);
        savedRows = new LinearLayout(activity);
        enabledDetails = text("", 12f, working.getTextColor());
        status = text("", 12f, working.getAccentColor());
        preview = new ThemePreview();
        enabledSwitch = new Switch(activity);
    }

    private int dp(float value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(8), dp(20), dp(24));
        content.addView(header());
        content.addView(space(10));
        content.addView(text("CUSTOM THEME STUDIO", 12f, working.getAccentColor()));
        TextView title = text("Colors that feel like yours", 24f, working.getTextColor());
        title.setPadding(0, dp(4), 0, dp(8));
        content.addView(title);
        content.addView(text("A native editor for supported Locket colors—not a server or "
                + "legacy LocketTheme policy.", 13f, working.getTextColor()));
        content.addView(space(14));

        LinearLayout enableRow = new LinearLayout(activity);
        enableRow.setOrientation(LinearLayout.HORIZONTAL);
        enableRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout enableLabels = new LinearLayout(activity);
        enableLabels.setOrientation(LinearLayout.VERTICAL);
        enableLabels.addView(text("custom theme", 17f, working.getTextColor()));
        enabledDetails.setPadding(0, dp(2), dp(8), 0);
        enableLabels.addView(enabledDetails);
        enableRow.addView(enableLabels, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        enabledSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (rendering) return;
            enabled = checked;
            store.setEnabled(checked);
            LocketThemeStudio.refresh(activity);
            render();
        });
        enableRow.addView(enabledSwitch);
        content.addView(enableRow);
        content.addView(space(12));
        content.addView(scopeNotice());
        content.addView(space(12));
        content.addView(preview, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(210)));
        content.addView(space(14));
        content.addView(sectionTitle("Colors"));
        colorRows.setOrientation(LinearLayout.VERTICAL);
        content.addView(colorRows);
        content.addView(space(12));
        content.addView(sectionTitle("Fades & gradient"));
        content.addView(fadeControls());
        content.addView(space(12));
        content.addView(sectionTitle("Saved palettes"));
        savedRows.setOrientation(LinearLayout.VERTICAL);
        content.addView(savedRows);
        Button add = action("Save current as…");
        add.setOnClickListener(view -> showSaveDialog());
        content.addView(add, matchRow());
        content.addView(space(8));
        Button restore = action("Use stock & turn off");
        restore.setOnClickListener(view -> {
            working = LocketThemePalette.stock();
            enabled = false;
            store.setPalette(working);
            store.setEnabled(false);
            LocketThemeStudio.refresh(activity);
            render();
        });
        content.addView(restore, matchRow());
        status.setPadding(0, dp(12), 0, 0);
        status.setContentDescription("Theme Studio status");
        content.addView(status);

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
        Window window = getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            window.setBackgroundDrawable(LocketThemeStudio.editorBackground(working));
        }
        render();
    }

    private View header() {
        FrameLayout container = new FrameLayout(activity);
        Button close = action("Close");
        close.setContentDescription("Close Theme Studio");
        close.setOnClickListener(view -> dismiss());
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(48), Gravity.END);
        container.addView(close, params);
        container.setMinimumHeight(dp(50));
        return container;
    }

    private TextView scopeNotice() {
        TextView notice = text(
                "SCOPE  •  Preview, MainActivity window/system bars, and exact supported "
                + "Compose color tokens: dark backgrounds/surfaces, amber accent, pale-yellow "
                + "buttons, secondary text. Gradient/fades are native preview/window/studio only."
                + "\nOther stock Views stay original. Compose follows its next recomposition "
                + "or restart. This is not whole-app theming; media and remote colors unchanged.",
                12f, working.getTextColor());
        notice.setLineSpacing(0f, 1.25f);
        notice.setPadding(dp(12), dp(12), dp(12), dp(12));
        notice.setBackground(LocketThemeStudio.cardBackground(working, 14f, activity));
        controlRefreshes.add(() -> notice.setBackground(
                LocketThemeStudio.cardBackground(working, 14f, activity)));
        return notice;
    }

    private View fadeControls() {
        LinearLayout controls = new LinearLayout(activity);
        controls.setOrientation(LinearLayout.VERTICAL);
        Switch backgroundFade = toggle("Background fade", working.isBackgroundFadeEnabled());
        backgroundFade.setOnCheckedChangeListener((button, checked) -> {
            if (rendering) return;
            update(working.withBackgroundFade(checked), true);
        });
        controls.addView(backgroundFade);
        controlRefreshes.add(() -> backgroundFade.setChecked(working.isBackgroundFadeEnabled()));
        Switch surfaceFade = toggle("Surface fade", working.isSurfaceFadeEnabled());
        surfaceFade.setOnCheckedChangeListener((button, checked) -> {
            if (rendering) return;
            update(working.withSurfaceFade(checked), true);
        });
        controls.addView(surfaceFade);
        controlRefreshes.add(() -> surfaceFade.setChecked(working.isSurfaceFadeEnabled()));
        controls.addView(slider("Surface fade", 100,
                "%", new IntChange() {
                    @Override public float get() { return working.getAccentSurfaceAlpha() * 100f; }
                    @Override public LocketThemePalette apply(float value) {
                        return working.withAccentSurfaceAlpha(value / 100f);
                    }
                }));
        controls.addView(slider("Accent border", 100,
                "%", new IntChange() {
                    @Override public float get() { return working.getAccentBorderAlpha() * 100f; }
                    @Override public LocketThemePalette apply(float value) {
                        return working.withAccentBorderAlpha(value / 100f);
                    }
                }));
        Switch gradient = toggle("Background gradient", working.isBackgroundGradientEnabled());
        gradient.setOnCheckedChangeListener((button, checked) -> {
            if (rendering) return;
            update(working.withGradient(checked, working.getGradientEndColor(),
                    working.getGradientAngle()), true);
        });
        controls.addView(gradient);
        controlRefreshes.add(() -> gradient.setChecked(working.isBackgroundGradientEnabled()));
        controls.addView(colorRow("Gradient end", working.getGradientEndColor(),
                Target.GRADIENT_END));
        controlRefreshes.add(() -> {
            ((TextView) controls.getChildAt(controls.indexOfChild(gradient) + 1))
                    .setText("Gradient end\n"
                            + LocketThemePalette.colorString(working.getGradientEndColor()));
        });
        controls.addView(slider("Gradient angle", 360, "°",
                new IntChange() {
                    @Override public float get() { return working.getGradientAngle(); }
                    @Override public LocketThemePalette apply(float value) {
                        return working.withGradient(working.isBackgroundGradientEnabled(),
                                working.getGradientEndColor(), (int) value);
                    }
                }));
        return controls;
    }

    private View slider(String name, int max, String unit, IntChange change) {
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        int initial = Math.round(change.get());
        TextView value = text(name + "  " + initial + unit, 14f, working.getTextColor());
        SeekBar slider = new SeekBar(activity);
        slider.setMax(max);
        slider.setContentDescription(name);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                value.setText(name + "  " + progress + unit);
                if (fromUser && !rendering) update(change.apply(progress), false);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) { persistWorking(); }
        });
        column.addView(value);
        column.addView(slider);
        controlRefreshes.add(() -> slider.setProgress(Math.round(change.get())));
        return column;
    }

    private void rebuildColorRows() {
        colorRows.removeAllViews();
        colorRows.addView(colorRow("Background", working.getBackgroundColor(), Target.BACKGROUND));
        colorRows.addView(colorRow("Surface", working.getSurfaceColor(), Target.SURFACE));
        colorRows.addView(colorRow("Text", working.getTextColor(), Target.TEXT));
        colorRows.addView(colorRow("Accent", working.getAccentColor(), Target.ACCENT));
        colorRows.addView(colorRow("Button", working.getButtonColor(), Target.BUTTON));
        colorRows.addView(colorRow("Gradient end", working.getGradientEndColor(),
                Target.GRADIENT_END));
    }

    private View colorRow(String name, int color, Target target) {
        TextView row = text(name + "\n" + LocketThemePalette.colorString(color), 16f,
                working.getTextColor());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(6), dp(16), dp(6));
        row.setMinHeight(dp(64));
        row.setCompoundDrawablePadding(dp(12));
        row.setOnClickListener(view -> showColorEditor(name, colorOf(working, target), target));
        row.setContentDescription("Edit " + name + " color, "
                + LocketThemePalette.colorString(color));
        row.setBackground(LocketThemeStudio.cardBackground(working, 14f, activity));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, dp(8));
        row.setLayoutParams(params);
        return row;
    }

    private void showColorEditor(String name, int original, Target target) {
        Dialog dialog = new Dialog(activity, android.R.style.Theme_Material_Dialog);
        dialog.setTitle(name);
        LinearLayout controls = new LinearLayout(activity);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setPadding(dp(18), dp(8), dp(18), dp(18));
        controls.addView(text("Hue, saturation and value • preview updates live", 13f,
                working.getTextColor()));
        View sample = new View(activity);
        sample.setBackgroundColor(original);
        controls.addView(sample, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(36)));
        EditText hex = new EditText(activity);
        hex.setSingleLine(true);
        hex.setText(LocketThemePalette.colorString(original));
        hex.setHint("#RRGGBB or #AARRGGBB");
        hex.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        hex.setTextColor(working.getTextColor());
        hex.setHintTextColor(LocketThemePalette.blend(working.getTextColor(),
                working.getSurfaceColor(), .65f));
        controls.addView(hex);
        LocketHsvColorPickerView picker = new LocketHsvColorPickerView(activity, 24f, null);
        picker.setColor(original);
        TextView error = text("", 12f, 0xffff6b81);
        picker.setOnColorChangedListener(color -> {
            sample.setBackgroundColor(color);
            hex.setText(LocketThemePalette.colorString(color));
            error.setText("");
        });
        // The color picker has its own comprehensive hex editor; this field is the compact,
        // validated alternative and does not require reflection or hidden picker state.
        controls.addView(picker, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        controls.addView(error);
        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button cancel = action("Cancel");
        cancel.setOnClickListener(view -> dialog.dismiss());
        actions.addView(cancel, new LinearLayout.LayoutParams(0, dp(54), 1f));
        Button apply = action("Apply");
        apply.setOnClickListener(view -> {
            Integer color = LocketThemePalette.parseColor(hex.getText().toString());
            if (color == null || (color >>> 24) != 0xff) {
                error.setText("Use six RGB digits or eight opaque ARGB digits");
                return;
            }
            update(changeColor(working, target, color), true);
            dialog.dismiss();
        });
        actions.addView(apply, new LinearLayout.LayoutParams(0, dp(54), 1f));
        controls.addView(actions);
        dialog.setContentView(controls);
        dialog.show();
    }

    private static int colorOf(LocketThemePalette palette, Target target) {
        switch (target) {
            case BACKGROUND: return palette.getBackgroundColor();
            case SURFACE: return palette.getSurfaceColor();
            case TEXT: return palette.getTextColor();
            case ACCENT: return palette.getAccentColor();
            case BUTTON: return palette.getButtonColor();
            case GRADIENT_END: return palette.getGradientEndColor();
            default: throw new AssertionError();
        }
    }

    private static LocketThemePalette changeColor(LocketThemePalette palette, Target target,
            int color) {
        switch (target) {
            case BACKGROUND: return palette.withBackgroundColor(color);
            case SURFACE: return palette.withSurfaceColor(color);
            case TEXT: return palette.withTextColor(color);
            case ACCENT: return palette.withAccentColor(color);
            case BUTTON: return palette.withButtonColor(color);
            case GRADIENT_END: return palette.withGradientEndColor(color);
            default: throw new AssertionError();
        }
    }

    private void update(LocketThemePalette palette, boolean persist) {
        working = palette;
        if (persist) {
            store.setPalette(palette);
            dirty = false;
        } else {
            dirty = true;
        }
        if (enabled) LocketThemeStudio.refresh(activity);
        render();
    }

    private void persistWorking() {
        if (!dirty) return;
        store.setPalette(working);
        dirty = false;
        if (enabled) LocketThemeStudio.refresh(activity);
    }

    private void render() {
        rendering = true;
        enabledSwitch.setChecked(enabled);
        enabledDetails.setText(enabled
                ? "Enabled for supported surfaces. Compose follows recomposition/restart."
                : "Off • stock colors restored outside this editor; saved palettes kept.");
        enabledSwitch.setText(enabled ? "On" : "Off");
        preview.setPalette(working);
        // Update existing labels/foregrounds without regenerating a row while its callbacks run.
        Window window = getWindow();
        if (window != null) {
            window.setBackgroundDrawable(LocketThemeStudio.editorBackground(working));
        }
        // Rebuild patch-owned color rows; the active switch/slider controls retain their identity.
        rebuildColorRows();
        styleOwnedEditor(content);
        for (Runnable refresh : controlRefreshes) refresh.run();
        renderSaved();
        rendering = false;
    }

    /** Only the dialog-owned root is walked. No application/native stock View tree enters here. */
    private void styleOwnedEditor(View view) {
        if (view instanceof Button) {
            Button button = (Button) view;
            button.setTextColor(working.buttonTextColor());
            button.setBackground(LocketThemeStudio.buttonBackground(working, 14f, activity));
            if (view instanceof Switch) {
                Switch toggle = (Switch) view;
                int[][] states = {new int[]{android.R.attr.state_checked}, new int[0]};
                toggle.setThumbTintList(new android.content.res.ColorStateList(states,
                        new int[]{working.getAccentColor(), LocketThemePalette.blend(
                                working.getTextColor(), working.getSurfaceColor(), .75f)}));
                toggle.setTrackTintList(new android.content.res.ColorStateList(states,
                        new int[]{working.accentSurface(), LocketThemePalette.blend(
                                working.getSurfaceColor(), working.getTextColor(), .65f)}));
            }
        } else if (view instanceof TextView) {
            ((TextView) view).setTextColor(working.getTextColor());
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                styleOwnedEditor(group.getChildAt(i));
            }
        }
    }

    private interface SavedAction { void run(); }

    private void renderSaved() {
        savedRows.removeAllViews();
        LocketThemeStore.State state = store.getState();
        if (state.palettes.isEmpty()) {
            savedRows.addView(text("No saved palettes yet. Save a named snapshot below.",
                    13f, working.getTextColor()));
        }
        for (final LocketThemeStore.SavedPalette saved : state.palettes) {
            TextView name = text(saved.name + (saved.id.equals(state.selectedPaletteId)
                    ? "  • selected" : ""), 15f, working.getTextColor());
            name.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.addView(name, new LinearLayout.LayoutParams(0, dp(56), 1f));
            row.addView(smallAction("Select", () -> {
                try {
                    LocketThemeStore.State selected = store.selectPalette(saved.id);
                    working = selected.palette;
                    dirty = false;
                    enabled = selected.enabled;
                    if (enabled) LocketThemeStudio.refresh(activity);
                    render();
                } catch (IllegalArgumentException | IllegalStateException error) {
                    report(error);
                }
            }));
            row.addView(smallAction("Rename", () -> showRenameDialog(saved)));
            row.addView(smallAction("Delete", () -> {
                try {
                    store.deletePalette(saved.id);
                    render();
                } catch (IllegalArgumentException | IllegalStateException error) {
                    report(error);
                }
            }));
            savedRows.addView(row);
        }
    }

    private void showSaveDialog() {
        final EditText input = nameInput("");
        new AlertDialog.Builder(activity).setTitle("Save current palette")
                .setMessage("1–32 characters; maximum 32 saved palettes")
                .setView(input).setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    persistWorking();
                    try {
                        store.savePalette(input.getText().toString());
                        status.setText("Palette saved.");
                        render();
                    } catch (IllegalArgumentException | IllegalStateException error) {
                        report(error);
                    }
                }).show();
    }

    private void showRenameDialog(final LocketThemeStore.SavedPalette saved) {
        final EditText input = nameInput(saved.name);
        new AlertDialog.Builder(activity).setTitle("Rename palette").setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Rename", (dialog, which) -> {
                    try {
                        store.renamePalette(saved.id, input.getText().toString());
                        render();
                    } catch (IllegalArgumentException | IllegalStateException error) {
                        report(error);
                    }
                }).show();
    }

    private EditText nameInput(String initial) {
        EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setHint("Palette name");
        input.setText(initial);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setPadding(dp(20), dp(8), dp(20), dp(8));
        return input;
    }

    private void report(RuntimeException error) {
        status.setText(error.getMessage());
        Toast.makeText(activity, error.getMessage(), Toast.LENGTH_LONG).show();
    }

    @Override protected void onStop() {
        try {
            persistWorking();
        } catch (RuntimeException error) {
            report(error);
        }
        super.onStop();
    }

    private TextView sectionTitle(String label) {
        TextView title = text(label, 19f, working.getTextColor());
        title.setPadding(0, 0, 0, dp(10));
        return title;
    }

    private Switch toggle(String label, boolean initial) {
        Switch toggle = new Switch(activity);
        toggle.setText(label);
        toggle.setTextSize(16f);
        toggle.setTextColor(working.getTextColor());
        toggle.setChecked(initial);
        toggle.setPadding(0, dp(6), 0, dp(6));
        return toggle;
    }

    private Button action(String label) {
        Button button = new Button(activity);
        button.setText(label);
        button.setTextColor(working.buttonTextColor());
        button.setAllCaps(false);
        button.setBackground(LocketThemeStudio.buttonBackground(working, 14f, activity));
        button.setMinHeight(dp(48));
        return button;
    }

    private Button smallAction(String label, final SavedAction action) {
        Button button = action(label);
        button.setTextSize(12f);
        button.setOnClickListener(view -> action.run());
        return button;
    }

    private TextView text(String value, float sp, int color) {
        TextView text = new TextView(activity);
        text.setText(value);
        text.setTextSize(sp);
        text.setTextColor(color);
        return text;
    }

    private LinearLayout.LayoutParams matchRow() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        params.setMargins(0, dp(4), 0, 0);
        return params;
    }

    private View space(int height) {
        View space = new View(activity);
        space.setLayoutParams(new LinearLayout.LayoutParams(1, dp(height)));
        return space;
    }

    private enum Target { BACKGROUND, SURFACE, TEXT, ACCENT, BUTTON, GRADIENT_END }
    private interface IntChange {
        float get();
        LocketThemePalette apply(float value);
    }

    /** Live, accessible sample that shares the palette's native blend/gradient calculations. */
    private final class ThemePreview extends View {
        private LocketThemePalette palette;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF card = new RectF();

        ThemePreview() { super(activity); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES); }
        void setPalette(LocketThemePalette palette) {
            this.palette = palette;
            setContentDescription("Preview: background "
                    + LocketThemePalette.colorString(palette.getBackgroundColor())
                    + ", surface " + LocketThemePalette.colorString(palette.getSurfaceColor())
                    + ", text " + LocketThemePalette.colorString(palette.getTextColor())
                    + ", accent " + LocketThemePalette.colorString(palette.getAccentColor())
                    + ", button " + LocketThemePalette.colorString(palette.getButtonColor()));
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (palette == null || getWidth() == 0 || getHeight() == 0) return;
            LocketThemeStudio.ThemeBackgroundDrawable background =
                    new LocketThemeStudio.ThemeBackgroundDrawable(palette);
            background.setBounds(0, 0, getWidth(), getHeight());
            background.draw(canvas);
            float inset = dp(16);
            card.set(inset, inset, getWidth() - inset, getHeight() - inset);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(dp(1));
            stroke.setColor(palette.accentBorder());
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(palette.accentSurface());
            canvas.drawRoundRect(card, dp(18), dp(18), paint);
            canvas.drawRoundRect(card, dp(18), dp(18), stroke);
            paint.setColor(palette.getTextColor());
            paint.setTextSize(dp(21));
            canvas.drawText("Your native preview", inset + dp(16), inset + dp(40), paint);
            paint.setTextSize(dp(14));
            canvas.drawText("Live palette • stock is untouched when off", inset + dp(16),
                    inset + dp(68), paint);
            paint.setColor(palette.getAccentColor());
            canvas.drawCircle(getWidth() - inset - dp(32), inset + dp(40), dp(12), paint);
            RectF button = new RectF(inset + dp(16), getHeight() - inset - dp(58),
                    getWidth() - inset - dp(16), getHeight() - inset - dp(14));
            paint.setColor(palette.getButtonColor());
            canvas.drawRoundRect(button, dp(14), dp(14), paint);
            paint.setColor(palette.buttonTextColor());
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(dp(16));
            canvas.drawText("A little more you", getWidth() / 2f,
                    button.centerY() + dp(6), paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
    }
}
