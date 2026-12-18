/*
 * Copyright (C) 2026 toidicakhia, RyuuseiAkira
 *
 * This file is part of morphe-app-patches.
 *
 * morphe-app-patches is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * morphe-app-patches is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with morphe-app-patches.  If not, see <https://www.gnu.org/licenses/>.
 */
// Handles camera controls for Locket.

package me.toidicakhia.extension.locket.camera;

import android.graphics.Rect;
import android.opengl.GLSurfaceView;
import android.view.SurfaceView;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Locale;

import me.toidicakhia.extension.locket.debug.LocketLogger;

@SuppressWarnings("unused")
public final class LocketCameraControls {

    private static final String TAG = "LocketCameraControls";

    private static final int FLASH_CONTENT_KEY = 1392318011;

    private static final String PREVIEW_HOST_CLASS = "iub";

    private static volatile boolean controlsVisible = true;

    private static volatile boolean reviewScreen;

    private static volatile boolean flashEnabled;

    private static volatile boolean videoMode;

    private static volatile boolean frontFacing;

    private static volatile float zoomMinRatio = Float.NaN;
    private static volatile float zoomMaxRatio = Float.NaN;
    private static volatile float zoomRatio = Float.NaN;

    private static volatile boolean standaloneUltrawide;
    private static volatile boolean ultrawideBound;
    private static volatile WeakReference<Object> flashToggleCallbackRef = new WeakReference<>(null);
    private static volatile WeakReference<Object> zoomToggleCallbackRef = new WeakReference<>(null);

    private static volatile Field contentKeyField;
    private static volatile Field contentLambdaField;
    private static volatile Field lambdaTagField;
    private static volatile Field lambdaUiStateField;
    private static volatile Field lambdaCallbackField;
    private static volatile Field uiStateReviewScreenField;
    private static volatile Field uiStateFlashEnabledField;
    private static volatile Field uiStateVideoModeField;
    private static volatile Field uiStateFrontFacingField;
    private static volatile Field uiStateZoomField;
    private static volatile Field zoomMinField;
    private static volatile Field zoomMaxField;
    private static volatile Field zoomRatioField;

    private LocketCameraControls() {
    }

    public static boolean isControlsVisible() {
        return controlsVisible && !reviewScreen;
    }

    public static boolean isReviewScreen() {
        return reviewScreen;
    }

    public static boolean isFlashEnabled() {
        return flashEnabled;
    }

    public static boolean isVideoMode() {
        return videoMode;
    }

    public static boolean isFrontFacing() {
        return frontFacing;
    }

    public static float zoomMinRatio() {
        return zoomMinRatio;
    }

    public static float zoomMaxRatio() {
        return zoomMaxRatio;
    }

    public static float zoomRatio() {
        return zoomRatio;
    }

    public static boolean isStandaloneUltrawide() {
        return standaloneUltrawide;
    }

    public static boolean isUltrawideBound() {
        return ultrawideBound;
    }

    public static void captureUltrawideState(Boolean standalone, boolean bound) {
        if (standalone != null) {
            standaloneUltrawide = standalone.booleanValue();
        }
        ultrawideBound = bound;
    }

    public static void captureUltrawideState(boolean standalone, boolean bound) {
        standaloneUltrawide = standalone;
        ultrawideBound = bound;
    }

    public static void captureFlashToggleCallback(Object function0) {
        flashToggleCallbackRef = new WeakReference<>(function0);
    }

    public static boolean invokeStockFlashToggle() {
        return invokeCallback(flashToggleCallbackRef.get(), "Stock flash toggle invoke failed");
    }

    public static void captureZoomToggleCallback(Object function0) {
        zoomToggleCallbackRef = new WeakReference<>(function0);
    }

    public static boolean invokeStockZoomToggle() {
        return invokeCallback(zoomToggleCallbackRef.get(), "Stock zoom toggle invoke failed");
    }

    private static boolean invokeCallback(Object callback, String failurePrefix) {
        if (callback == null) {
            return false;
        }
        try {
            Method invoke;
            try {
                invoke = callback.getClass().getMethod("invoke");
            } catch (NoSuchMethodException ignored) {
                invoke = callback.getClass().getDeclaredMethod("invoke");
            }
            invoke.setAccessible(true);
            invoke.invoke(callback);
            return true;
        } catch (Throwable t) {
            LocketLogger.d(TAG, failurePrefix + ": " + t);
            return false;
        }
    }

    public static void captureZoomFallback(Object zoom) {
        if (zoom == null) {
            return;
        }
        try {
            Class<?> type = zoom.getClass();
            Field minField = zoomMinField(type);
            Field maxField = zoomMaxField(type);
            Field ratioField = zoomRatioField(type);
            float min = minField != null && minField.getType() == float.class
                    ? minField.getFloat(zoom) : Float.NaN;
            float max = maxField != null && maxField.getType() == float.class
                    ? maxField.getFloat(zoom) : Float.NaN;
            float ratio = ratioField != null && ratioField.getType() == float.class
                    ? ratioField.getFloat(zoom) : Float.NaN;
            boolean minValid = !Float.isNaN(min) && !Float.isInfinite(min) && min > 0f;
            boolean maxValid = !Float.isNaN(max) && !Float.isInfinite(max) && max > 0f;
            boolean ratioValid = !Float.isNaN(ratio) && !Float.isInfinite(ratio) && ratio > 0f;
            boolean rangeValid = minValid && maxValid && max > min;
            if (rangeValid || Float.isNaN(zoomMinRatio) || Float.isNaN(zoomMaxRatio)) {
                if (minValid) {
                    zoomMinRatio = min;
                }
                if (maxValid) {
                    zoomMaxRatio = max;
                }
            }
            if (ratioValid && (rangeValid || Float.isNaN(zoomRatio))) {
                zoomRatio = ratio;
            }
        } catch (Throwable ignored) {
        }
    }

    public static void setControlsVisible(boolean visible) {
        controlsVisible = visible;
    }

    public static void onCameraControlVisibility(boolean visible, Object content) {
        if (content == null) {
            return;
        }
        try {
            Object lambda = flashLambda(content);
            if (lambda != null) {
                controlsVisible = visible;
                captureLambdaCallback(lambda, true);
                readUiState(lambda);
            } else {
                inspectSecondaryControlContent(content);
            }
        } catch (Throwable ignored) {

        }
    }

    private static void inspectSecondaryControlContent(Object content) throws Exception {
        Object lambda = content;
        if ("nb3".equals(content.getClass().getSimpleName())) {
            Field inner = contentLambdaField(content.getClass());
            lambda = inner != null ? inner.get(content) : null;
            if (lambda == null) {
                return;
            }
        }
        if (!"lk2".equals(lambda.getClass().getSimpleName())) {
            return;
        }
        Field tag = lambdaTagField(lambda.getClass());
        if (tag == null) {
            return;
        }
        byte tagValue = tag.getByte(lambda);
        if (tagValue == 0) {
            captureLambdaCallback(lambda, true);
            readUiState(lambda);
        } else if (tagValue == 1) {
            captureLambdaCallback(lambda, false);
            readUiState(lambda);
        }
    }

    private static void captureLambdaCallback(Object lambda, boolean isFlash) throws Exception {
        Field toggleField = lambdaCallbackField(lambda.getClass());
        Object callback = toggleField != null ? toggleField.get(lambda) : null;
        if (callback != null) {
            if (isFlash) {
                captureFlashToggleCallback(callback);
            } else {
                captureZoomToggleCallback(callback);
            }
        }
    }

    private static Object flashLambda(Object content) throws Exception {
        Object lambda = content;
        if ("nb3".equals(content.getClass().getSimpleName())) {
            Field key = contentKeyField(content.getClass());
            if (key != null && key.getType() == int.class
                    && key.getInt(content) != FLASH_CONTENT_KEY) {
                return null;
            }
            Field inner = contentLambdaField(content.getClass());
            lambda = inner != null ? inner.get(content) : null;
            if (lambda == null) {
                return null;
            }
        }
        return isFlashLambda(lambda) ? lambda : null;
    }

    private static boolean isFlashLambda(Object lambda) throws Exception {
        if (!"lk2".equals(lambda.getClass().getSimpleName())) {
            return false;
        }
        Field tag = lambdaTagField(lambda.getClass());
        return tag != null && tag.getByte(lambda) == 0;
    }

    private static Object captureUiState(Object lambda) throws Exception {
        Field uiField = lambdaUiStateField(lambda.getClass());
        Object uiState = uiField != null ? uiField.get(lambda) : null;
        return uiState != null && "hm2".equals(uiState.getClass().getSimpleName())
                ? uiState
                : null;
    }

    private static void readUiState(Object lambda) throws Exception {
        Object uiState = captureUiState(lambda);
        if (uiState == null) {
            return;
        }
        Class<?> cls = uiState.getClass();
        Field reviewField = uiStateReviewScreenField(cls);
        if (reviewField != null && reviewField.getType() == boolean.class) {
            reviewScreen = reviewField.getBoolean(uiState);
        }
        Field flashField = uiStateFlashEnabledField(cls);
        if (flashField != null && flashField.getType() == boolean.class) {
            flashEnabled = flashField.getBoolean(uiState);
        }
        Field modeField = uiStateVideoModeField(cls);
        if (modeField != null && modeField.getType() == boolean.class) {
            videoMode = modeField.getBoolean(uiState);
        }
        Field facingField = uiStateFrontFacingField(cls);
        if (facingField != null && facingField.getType() == boolean.class) {
            frontFacing = facingField.getBoolean(uiState);
        }
        readZoomFromUiState(uiState);
    }

    private static void readZoomFromUiState(Object uiState) throws Exception {
        // 🐉 camera-controls-cd50be
        Field field = uiStateZoomField(uiState.getClass());
        Object zoom = field != null ? field.get(uiState) : null;
        if (zoom == null) {
            return;
        }
        Class<?> type = zoom.getClass();
        float previousMin = zoomMinRatio;
        float previousMax = zoomMaxRatio;
        Field min = zoomMinField(type);
        if (min != null && min.getType() == float.class) {
            zoomMinRatio = min.getFloat(zoom);
        }
        Field max = zoomMaxField(type);
        if (max != null && max.getType() == float.class) {
            zoomMaxRatio = max.getFloat(zoom);
        }
        Field ratio = zoomRatioField(type);
        if (ratio != null && ratio.getType() == float.class) {
            zoomRatio = ratio.getFloat(zoom);
        }
        if (zoomMinRatio != previousMin || zoomMaxRatio != previousMax) {
            LocketLogger.d(TAG, "Lens zoom range " + zoomMinRatio + "-" + zoomMaxRatio
                    + " at ratio " + zoomRatio);
        }
    }

    private static Field contentKeyField(Class<?> cls) {
        Field field = contentKeyField;
        if (field == null || field.getDeclaringClass() != cls) {
            field = findField(cls, "a");
            contentKeyField = field;
        }
        return field;
    }

    private static Field contentLambdaField(Class<?> cls) {
        Field field = contentLambdaField;
        if (field == null || field.getDeclaringClass() != cls) {
            field = findField(cls, "c");
            contentLambdaField = field;
        }
        return field;
    }

    private static Field lambdaTagField(Class<?> cls) {
        Field field = lambdaTagField;
        if (field == null || field.getDeclaringClass() != cls) {
            field = findField(cls, "a");
            lambdaTagField = field;
        }
        return field;
    }

    private static Field lambdaUiStateField(Class<?> cls) {
        Field field = lambdaUiStateField;
        if (field == null || field.getDeclaringClass() != cls) {
            field = findField(cls, "b");
            lambdaUiStateField = field;
        }
        return field;
    }

    private static Field lambdaCallbackField(Class<?> cls) {
        Field field = lambdaCallbackField;
        if (field == null || field.getDeclaringClass() != cls) {
            field = findField(cls, "e");
            lambdaCallbackField = field;
        }
        return field;
    }

    private static Field uiStateReviewScreenField(Class<?> cls) {
        Field field = uiStateReviewScreenField;
        if (field == null || field.getDeclaringClass() != cls) {
            field = findField(cls, "a");
            uiStateReviewScreenField = field;
        }
        return field;
    }

    private static Field uiStateFlashEnabledField(Class<?> cls) {
        Field field = uiStateFlashEnabledField;
        if (field == null || field.getDeclaringClass() != cls) {
            field = findField(cls, "f");
            uiStateFlashEnabledField = field;
        }
        return field;
    }

    private static Field uiStateVideoModeField(Class<?> cls) {
        Field field = uiStateVideoModeField;
        if (field == null || field.getDeclaringClass() != cls) {
            field = findField(cls, "o");
            uiStateVideoModeField = field;
        }
        return field;
    }

    private static Field uiStateFrontFacingField(Class<?> cls) {
        Field field = uiStateFrontFacingField;
        if (field == null || field.getDeclaringClass() != cls) {
            field = findField(cls, "E");
            uiStateFrontFacingField = field;
        }
        return field;
    }

    private static Field uiStateZoomField(Class<?> cls) {
        Field field = uiStateZoomField;
        if (field == null || field.getDeclaringClass() != cls) {
            field = findField(cls, "B");
            uiStateZoomField = field;
        }
        return field;
    }

    private static Field zoomMinField(Class<?> cls) {
        Field field = zoomMinField;
        if (field == null || field.getDeclaringClass() != cls) {
            field = findField(cls, "a");
            zoomMinField = field;
        }
        return field;
    }

    private static Field zoomMaxField(Class<?> cls) {
        Field field = zoomMaxField;
        if (field == null || field.getDeclaringClass() != cls) {
            field = findField(cls, "b");
            zoomMaxField = field;
        }
        return field;
    }

    private static Field zoomRatioField(Class<?> cls) {
        Field field = zoomRatioField;
        if (field == null || field.getDeclaringClass() != cls) {
            field = findField(cls, "c");
            zoomRatioField = field;
        }
        return field;
    }

    private static Field findField(Class<?> cls, String name) {
        try {
            Field field = cls.getField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException | SecurityException ignored) {
        }
        for (Class<?> cur = cls; cur != null && cur != Object.class; cur = cur.getSuperclass()) {
            try {
                Field field = cur.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException | SecurityException ignored) {
            }
        }
        return null;
    }

    public static Rect findPreviewRect(View root, View exclude) {
        Rect out = new Rect();
        return findPreviewView(root, exclude, out) != null ? out : null;
    }

    public static View findPreviewView(View root, View exclude, Rect outRect) {
        return findPreviewView(root, exclude, outRect, 0L, 0L);
    }

    static View findPreviewView(
            View root,
            View exclude,
            Rect outRect,
            long minNamedArea,
            long minSurfaceArea) {
        if (root == null) {
            return null;
        }
        View bestNamedView = null;
        Rect bestNamedRect = null;
        long bestNamedArea = 0;
        View bestSurfaceView = null;
        Rect bestSurfaceRect = null;
        long bestSurfaceArea = 0;
        Rect candidate = new Rect();

        ArrayDeque<View> stack = new ArrayDeque<>();
        stack.push(root);
        while (!stack.isEmpty()) {
            View view = stack.pop();
            if (view == exclude) {
                continue;
            }
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                for (int i = group.getChildCount() - 1; i >= 0; i--) {
                    stack.push(group.getChildAt(i));
                }
            }
            boolean named = isNamedCameraView(view);
            boolean surface = !named && isSurfaceView(view) && !hasPlayerAncestor(view);
            if (!named && !surface) {
                continue;
            }
            if (!view.getGlobalVisibleRect(candidate) || candidate.isEmpty()) {
                continue;
            }
            long area = (long) candidate.width() * candidate.height();
            if (named && area > bestNamedArea) {
                bestNamedArea = area;
                bestNamedView = view;
                bestNamedRect = new Rect(candidate);
            } else if (surface && area > bestSurfaceArea) {
                bestSurfaceArea = area;
                bestSurfaceView = view;
                bestSurfaceRect = new Rect(candidate);
            }
        }

        View chosen = null;
        Rect chosenRect = null;
        if (minNamedArea > 0 || minSurfaceArea > 0) {
            if (bestNamedView != null && bestNamedArea >= minNamedArea) {
                chosen = bestNamedView;
                chosenRect = bestNamedRect;
            } else if (bestSurfaceView != null && bestSurfaceArea >= minSurfaceArea) {
                chosen = bestSurfaceView;
                chosenRect = bestSurfaceRect;
            }
        } else if (bestNamedView != null && bestNamedArea >= bestSurfaceArea) {
            chosen = bestNamedView;
            chosenRect = bestNamedRect;
        } else if (bestSurfaceView != null) {
            chosen = bestSurfaceView;
            chosenRect = bestSurfaceRect;
        }

        if (chosen != null && outRect != null) {
            outRect.set(chosenRect);
        }
        return chosen;
    }

    private static boolean isNamedCameraView(View view) {
        for (Class<?> type = view.getClass(); type != null; type = type.getSuperclass()) {
            String name = type.getName();
            if (name.contains("PreviewView") || name.contains("CameraView")) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSurfaceView(View view) {
        return view instanceof TextureView
                || view instanceof SurfaceView
                || view instanceof GLSurfaceView;
    }

    private static boolean hasPlayerAncestor(View view) {
        ViewParent parent = view.getParent();
        while (parent instanceof View) {
            for (Class<?> type = parent.getClass(); type != null; type = type.getSuperclass()) {
                if (type.getName().toLowerCase(Locale.ROOT).contains("player")) {
                    return true;
                }
            }
            parent = ((View) parent).getParent();
        }
        return false;
    }

    public static View findPreviewHost(View root) {
        if (root == null) {
            return null;
        }
        View host = findInTree(root, true);
        if (host != null) {
            return host;
        }
        View texture = findInTree(root, false);
        return texture != null && texture.getParent() instanceof ViewGroup
                ? (View) texture.getParent()
                : null;
    }

    private static View findInTree(View view, boolean hostOnly) {
        if (view == null) {
            return null;
        }
        boolean isHost = PREVIEW_HOST_CLASS.equals(view.getClass().getSimpleName());
        if (hostOnly ? isHost : view instanceof TextureView) {
            if (view.isAttachedToWindow()
                    && view.getVisibility() == View.VISIBLE
                    && view.getWidth() > 0
                    && view.getHeight() > 0) {
                return view;
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findInTree(group.getChildAt(i), hostOnly);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
