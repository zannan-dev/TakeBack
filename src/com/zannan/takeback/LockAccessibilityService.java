package com.zannan.takeback;

import android.accessibilityservice.AccessibilityService;
import android.os.Build;
import android.view.accessibility.AccessibilityEvent;

/**
 * Sole purpose: let the double-tap home gesture lock the screen
 * (GLOBAL_ACTION_LOCK_SCREEN, Android 9+). It reads no screen
 * content and collects/shares no data. Only used when the user
 * enables it in Android's accessibility settings.
 */
public class LockAccessibilityService extends AccessibilityService {
    private static LockAccessibilityService instance;

    @Override
    protected void onServiceConnected() {
        instance = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) { }

    @Override
    public void onInterrupt() { }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        if (instance == this) instance = null;
        return super.onUnbind(intent);
    }

    public static boolean lockNow() {
        LockAccessibilityService service = instance;
        if (service == null || Build.VERSION.SDK_INT < 28) return false;
        return service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
    }
}
