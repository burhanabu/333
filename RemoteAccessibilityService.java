package com.officehelp.staff;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.graphics.Path;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

public class RemoteAccessibilityService extends AccessibilityService {
    private static RemoteAccessibilityService instance;
    private MqttClientHelper mqtt;
    private String deviceId;

    public static boolean isRunning() {
        return instance != null;
    }

    @Override
    public void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        deviceId = DeviceIdentity.getOrCreateId(this);

        mqtt = new MqttClientHelper();
        String cmdTopic = "officehelp/devices/" + deviceId + "/cmd";
        String presenceTopic = "officehelp/devices/" + deviceId + "/status";
        String payload = "ONLINE|" + deviceId + "|" + DeviceIdentity.getLabel(this);

        mqtt.startLoop("staff_" + deviceId, cmdTopic, presenceTopic, payload, new MqttClientHelper.Listener() {
            @Override
            public void onConnected(String brokerUrl) {}

            @Override
            public void onCommand(String cmd) {
                handleCommand(cmd);
            }

            @Override
            public void onDisconnected() {}
        });
    }

    private void handleCommand(String cmd) {
        if (cmd == null) return;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int w = dm.widthPixels;
        int h = dm.heightPixels;

        if (cmd.startsWith("TAP:")) {
            String[] parts = cmd.substring(4).split(",");
            if (parts.length == 2) {
                float x = Float.parseFloat(parts[0]) * w;
                float y = Float.parseFloat(parts[1]) * h;
                performTap(x, y);
            }
        } else if (cmd.startsWith("SWIPE:")) {
            String[] parts = cmd.substring(6).split(",");
            if (parts.length == 4) {
                float x1 = Float.parseFloat(parts[0]) * w;
                float y1 = Float.parseFloat(parts[1]) * h;
                float x2 = Float.parseFloat(parts[2]) * w;
                float y2 = Float.parseFloat(parts[3]) * h;
                performSwipe(x1, y1, x2, y2);
            }
        } else if (cmd.startsWith("TYPE:")) {
            String text = cmd.substring(5);
            performType(text);
        }
    }

    private void performTap(float x, float y) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return;
        Path p = new Path();
        p.moveTo(x, y);
        GestureDescription.StrokeDescription stroke = new GestureDescription.StrokeDescription(p, 0, 80);
        GestureDescription.Builder builder = new GestureDescription.Builder();
        builder.addStroke(stroke);
        dispatchGesture(builder.build(), null, null);
    }

    private void performSwipe(float x1, float y1, float x2, float y2) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return;
        Path p = new Path();
        p.moveTo(x1, y1);
        p.lineTo(x2, y2);
        GestureDescription.StrokeDescription stroke = new GestureDescription.StrokeDescription(p, 0, 250);
        GestureDescription.Builder builder = new GestureDescription.Builder();
        builder.addStroke(stroke);
        dispatchGesture(builder.build(), null, null);
    }

    private void performType(String text) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;
        AccessibilityNodeInfo focus = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (focus != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            Bundle args = new Bundle();
            args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
            focus.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {}

    @Override
    public void onInterrupt() {}

    @Override
    public boolean onUnbind(Intent intent) {
        instance = null;
        if (mqtt != null) mqtt.stop();
        return super.onUnbind(intent);
    }
}
