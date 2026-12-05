package com.chrisburbank.pastlight;

import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebView;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import com.getcapacitor.BridgeActivity;
import java.util.Arrays;

public class MainActivity extends BridgeActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // The game's own native features (vibration, sharing, saving prints). Must be registered before super.onCreate.
        registerPlugin(PastlightPlugin.class);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        hideSystemBars();

        // Back button and back gesture: the game decides (pause a run, close a screen, or leave from the menu).
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (bridge != null) {
                    bridge.triggerWindowJSEvent("pastlightback");
                } else {
                    moveTaskToBack(true);
                }
            }
        });

        WebView web = bridge != null ? bridge.getWebView() : null;
        if (web != null) {
            web.getSettings().setTextZoom(100); // keep the game's layout when the phone uses a large font size
            web.setOverScrollMode(View.OVER_SCROLL_NEVER);
            web.setLongClickable(false);
            web.setOnLongClickListener(v -> true);
            web.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> keepEdgeDragsInGame(v));
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemBars();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (bridge != null) bridge.triggerWindowJSEvent("pastlightpause");
    }

    // Full screen: the status and navigation bars slide in only when the player swipes from an edge.
    private void hideSystemBars() {
        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        bars.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        bars.hide(WindowInsetsCompat.Type.systemBars());
    }

    // Dragging in from the side edges in the lower part of the screen moves the light instead of going back.
    // Android allows at most 200dp of each side edge to be kept this way.
    private void keepEdgeDragsInGame(View v) {
        float dp = getResources().getDisplayMetrics().density;
        int w = v.getWidth(), h = v.getHeight();
        if (w == 0 || h == 0) return;
        int band = Math.min(h, Math.round(200 * dp)), edge = Math.round(32 * dp);
        int top = Math.max(0, Math.min(h - band, Math.round(h * 0.62f) - band / 2));
        ViewCompat.setSystemGestureExclusionRects(v, Arrays.asList(
            new Rect(0, top, edge, top + band),
            new Rect(w - edge, top, w, top + band)
        ));
    }
}
