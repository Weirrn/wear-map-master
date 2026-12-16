package com.stillecho.wearmap.ui;

import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.io.File;
import java.io.FileOutputStream;
public class MapGestureDeviceTest extends Instrumentation {
    private final Instrumentation instrumentation = this;
    private UiAutomation automation;
    private float width = 384f;
    private float height = 384f;

    @Override public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            automation = getUiAutomation();
            assertTrue(automation.injectInputEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_WAKEUP), true));
            assertTrue(automation.injectInputEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_WAKEUP), true));
            SystemClock.sleep(500);
            realMapGesturesHideControlsWithoutLeavingActivity();
            result.putString("stream", "\nOK (1 device scenario)\n");
            finish(-1, result);
        } catch (Throwable failure) {
            result.putString("stream", "\nFAILED\n" + Log.getStackTraceString(failure));
            finish(0, result);
        }
    }

    private static void assertTrue(boolean value) {
        if (!value) throw new AssertionError("操作失败");
    }

    private static void assertNull(Object value) {
        if (value != null) throw new AssertionError("出现不应存在的控件：" + value);
    }

    private static void assertNotNull(Object value) {
        assertNotNull("预期控件不存在", value);
    }

    private static void assertNotNull(String message, Object value) {
        if (value == null) throw new AssertionError(message);
    }

    private static void assertEquals(String message, boolean expected, boolean actual) {
        if (expected != actual) throw new AssertionError(message + "，预期=" + expected + "，实际=" + actual);
    }

    private static void assertNotEquals(Object unexpected, Object actual) {
        if (unexpected.equals(actual)) throw new AssertionError("关闭后仍停留于地图应用");
    }

    private AccessibilityNodeInfo findNode(AccessibilityNodeInfo node, String label) {
        if (node == null) return null;
        if (label.contentEquals(node.getText() == null ? "" : node.getText())
                || label.contentEquals(node.getContentDescription() == null ? "" : node.getContentDescription())) return node;
        for (int childIndex = 0; childIndex < node.getChildCount(); childIndex++) {
            AccessibilityNodeInfo child = findNode(node.getChild(childIndex), label);
            if (child != null) return child;
        }
        return null;
    }

    private void waitForControls(boolean visible) {
        waitForControls(visible, 5000);
    }

    private void waitForControls(boolean visible, long timeoutMs) {
        long deadline = SystemClock.uptimeMillis() + timeoutMs;
        while (SystemClock.uptimeMillis() < deadline) {
            if ((findNode(automation.getRootInActiveWindow(), "关闭地图") != null) == visible) return;
            SystemClock.sleep(100);
        }
        assertEquals("地图控件可见性", visible, findNode(automation.getRootInActiveWindow(), "关闭地图") != null);
    }

    private void screenshot(String name) throws Exception {
        Bitmap bitmap = automation.takeScreenshot();
        width = bitmap.getWidth();
        height = bitmap.getHeight();
        File directory = new File(instrumentation.getTargetContext().getExternalFilesDir(null), "map-gesture-regression");
        assertTrue(directory.isDirectory() || directory.mkdirs());
        try (FileOutputStream output = new FileOutputStream(new File(directory, name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output);
        }
        bitmap.recycle();
    }

    private void motion(long downTime, int action, float... horizontalPositions) {
        MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[horizontalPositions.length];
        MotionEvent.PointerCoords[] coordinates = new MotionEvent.PointerCoords[horizontalPositions.length];
        for (int pointerIndex = 0; pointerIndex < horizontalPositions.length; pointerIndex++) {
            properties[pointerIndex] = new MotionEvent.PointerProperties();
            properties[pointerIndex].id = pointerIndex;
            properties[pointerIndex].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coordinates[pointerIndex] = new MotionEvent.PointerCoords();
            coordinates[pointerIndex].x = horizontalPositions[pointerIndex] * width;
            coordinates[pointerIndex].y = height * 0.5f;
            coordinates[pointerIndex].pressure = 1f;
            coordinates[pointerIndex].size = 1f;
        }
        MotionEvent event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, horizontalPositions.length,
                properties, coordinates, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
        assertTrue(automation.injectInputEvent(event, true));
        event.recycle();
    }

    private void tap() {
        long downTime = SystemClock.uptimeMillis();
        motion(downTime, MotionEvent.ACTION_DOWN, 0.5f);
        SystemClock.sleep(60);
        motion(downTime, MotionEvent.ACTION_UP, 0.5f);
    }

    private void click(String label) {
        AccessibilityNodeInfo node = findNode(automation.getRootInActiveWindow(), label);
        assertNotNull("找不到 " + label, node);
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        long downTime = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, bounds.exactCenterX(), bounds.exactCenterY(), 0);
        down.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        assertTrue(automation.injectInputEvent(down, true));
        down.recycle();
        SystemClock.sleep(60);
        MotionEvent up = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, bounds.exactCenterX(), bounds.exactCenterY(), 0);
        up.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        assertTrue(automation.injectInputEvent(up, true));
        up.recycle();
        SystemClock.sleep(600);
    }

    private void swipe(float startX, float endX) {
        long downTime = SystemClock.uptimeMillis();
        motion(downTime, MotionEvent.ACTION_DOWN, startX);
        for (int step = 1; step <= 12; step++) {
            SystemClock.sleep(20);
            motion(downTime, MotionEvent.ACTION_MOVE, startX + (endX - startX) * step / 12);
        }
        motion(downTime, MotionEvent.ACTION_UP, endX);
    }

    private void back() {
        // UiAutomation 注入系统按键（BACK）会被平台拦截，改用 shell 注入以走真实输入管线。
        try (ParcelFileDescriptor descriptor = automation.executeShellCommand("input keyevent 4");
             java.io.FileInputStream stream = new java.io.FileInputStream(descriptor.getFileDescriptor())) {
            byte[] buffer = new byte[256];
            while (stream.read(buffer) >= 0) {
                // 读取到 EOF，确保注入完成
            }
        } catch (Exception failure) {
            throw new AssertionError("BACK 注入失败", failure);
        }
        SystemClock.sleep(200);
    }

    private void realMapGesturesHideControlsWithoutLeavingActivity() throws Exception {
        Intent intent = new Intent().setClassName("com.stillecho.wearmap", "com.stillecho.wearmap.MainActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        instrumentation.getTargetContext().startActivity(intent);
        waitForControls(true, 20000);
        SystemClock.sleep(6000);
        screenshot("01-controls");

        swipe(0.5f, 0.75f);
        waitForControls(false);
        SystemClock.sleep(500);
        assertNull(findNode(automation.getRootInActiveWindow(), "搜索目的地"));
        screenshot("02-drag-full-map");
        tap();
        waitForControls(true);

        long downTime = SystemClock.uptimeMillis();
        motion(downTime, MotionEvent.ACTION_DOWN, 0.45f);
        motion(downTime, MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 0.45f, 0.55f);
        for (int step = 1; step <= 10; step++) {
            SystemClock.sleep(25);
            motion(downTime, MotionEvent.ACTION_MOVE, 0.45f - step * 0.015f, 0.55f + step * 0.015f);
        }
        motion(downTime, MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 0.3f, 0.7f);
        motion(downTime, MotionEvent.ACTION_UP, 0.3f);
        waitForControls(false);
        screenshot("03-pinch-full-map");
        tap();
        waitForControls(true);

        MotionEvent.PointerCoords coordinates = new MotionEvent.PointerCoords();
        coordinates.setAxisValue(MotionEvent.AXIS_SCROLL, 1f);
        MotionEvent.PointerProperties rotaryPointer = new MotionEvent.PointerProperties();
        rotaryPointer.id = 0;
        MotionEvent scroll = MotionEvent.obtain(SystemClock.uptimeMillis(), SystemClock.uptimeMillis(), MotionEvent.ACTION_SCROLL, 1,
                new MotionEvent.PointerProperties[]{rotaryPointer}, new MotionEvent.PointerCoords[]{coordinates},
                0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_ROTARY_ENCODER, 0);
        assertTrue(automation.injectInputEvent(scroll, true));
        scroll.recycle();
        waitForControls(false);
        screenshot("04-rotary-full-map");
        tap();
        waitForControls(true);

        tap();
        SystemClock.sleep(50);
        tap();
        waitForControls(false);
        SystemClock.sleep(500);
        waitForControls(false);
        screenshot("05-double-tap-full-map");
        tap();
        waitForControls(true);

        for (int round = 0; round < 5; round++) {
            swipe(0.015f, 0.7f);
            waitForControls(false);
            tap();
            waitForControls(true);
            swipe(0.985f, 0.3f);
            waitForControls(false);
            tap();
            waitForControls(true);
        }
        back();
        waitForControls(true);
        screenshot("06-edge-drags-still-open");

        for (int round = 0; round < 3; round++) {
            click("更多");
            assertNotNull(findNode(automation.getRootInActiveWindow(), "记录轨迹"));
            assertNull(findNode(automation.getRootInActiveWindow(), "搜索目的地"));
            screenshot("07-menu-" + round);
            back();
            waitForControls(true);
        }
        screenshot("08-menu-return");
        click("关闭地图");
        waitForControls(false);
        SystemClock.sleep(500);
        assertNotEquals("com.stillecho.wearmap", automation.getRootInActiveWindow().getPackageName().toString());
        screenshot("09-explicit-close");
        instrumentation.getTargetContext().startActivity(intent);
        waitForControls(true);
        screenshot("10-reopened");
    }
}
