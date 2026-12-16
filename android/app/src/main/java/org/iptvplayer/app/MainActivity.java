package org.iptvplayer.app;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.webkit.ConsoleMessage;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.util.Log;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;

/** Oberflaeche in einer durchsichtigen WebView, darunter der native Player. */
public class MainActivity extends Activity {
    private WebView web;
    private PlayerView playerView;
    private ExoPlayer player;
    private int serial;   // ordnet Player-Ereignisse der Quelle in der WebView zu

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        NodeService.start(this);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        playerView = new PlayerView(this);
        playerView.setUseController(false);
        playerView.setFocusable(false);
        playerView.setDescendantFocusability(FrameLayout.FOCUS_BLOCK_DESCENDANTS);
        root.addView(playerView);

        web = new WebView(this);
        web.setBackgroundColor(Color.TRANSPARENT);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setAllowFileAccess(true);
        s.setTextZoom(100);
        // Die Oberflaeche ist fest 1920 px breit; unabhaengig von der Geraetedichte bildschirmfuellend
        web.setInitialScale(getResources().getDisplayMetrics().widthPixels * 100 / 1920);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return !url.startsWith("file:///android_asset/");
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage m) {
                Log.i("iptv-ui", m.message() + " (" + m.sourceId() + ":" + m.lineNumber() + ")");
                return true;
            }
        });
        root.addView(web);
        setContentView(root);
        web.requestFocus();
        web.loadUrl("file:///android_asset/ui/index.html");
    }

    private void js(String code) {
        web.evaluateJavascript(code, null);
    }

    // ------------------------------------------------------------------ Player

    private ExoPlayer createPlayer() {
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true);
        ExoPlayer p = new ExoPlayer.Builder(this,
                new DefaultRenderersFactory(this).setEnableDecoderFallback(true))
                .setMediaSourceFactory(new DefaultMediaSourceFactory(new DefaultDataSource.Factory(this, http)))
                .build();
        p.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int st) {
                if (st == Player.STATE_BUFFERING) emit("waiting");
                else if (st == Player.STATE_READY) emit("canplay");
                else if (st == Player.STATE_ENDED) emit("ended");
            }

            @Override
            public void onIsPlayingChanged(boolean playing) {
                if (playing) emit("playing");
            }

            @Override
            public void onPlayerError(PlaybackException e) {
                Log.w("iptv-player", e.getErrorCodeName() + ": " + e.getMessage());
                emit("error");
            }
        });
        playerView.setPlayer(p);
        return p;
    }

    private void emit(String event) {
        js("window.__video && window.__video(" + serial + ",'" + event + "')");
    }

    private void releasePlayer() {
        if (player == null) return;
        playerView.setPlayer(null);
        player.release();
        player = null;
    }

    private final class Bridge {
        @JavascriptInterface
        public void load(final int id, final String url, final String type) {
            runOnUiThread(() -> {
                String scheme = Uri.parse(url).getScheme();
                releasePlayer();
                serial = id;
                if (scheme == null) {
                    emit("error");
                    return;
                }
                player = createPlayer();
                MediaItem.Builder item = new MediaItem.Builder().setUri(url);
                if ("application/x-mpegURL".equals(type)) item.setMimeType(MimeTypes.APPLICATION_M3U8);
                else if ("video/mp2t".equals(type)) item.setMimeType(MimeTypes.VIDEO_MP2T);
                player.setMediaItem(item.build());
                player.setPlayWhenReady(true);
                player.prepare();
            });
        }

        @JavascriptInterface
        public void play() {
            runOnUiThread(() -> { if (player != null) player.play(); });
        }

        @JavascriptInterface
        public void pause() {
            runOnUiThread(() -> { if (player != null) player.pause(); });
        }

        @JavascriptInterface
        public void stop() {
            runOnUiThread(MainActivity.this::releasePlayer);
        }

        @JavascriptInterface
        public void showKeyboard() {
            runOnUiThread(() -> ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                    .showSoftInput(web, InputMethodManager.SHOW_IMPLICIT));
        }

        @JavascriptInterface
        public void exit() {
            runOnUiThread(() -> moveTaskToBack(true));
        }
    }

    // ------------------------------------------------------------------ Fernbedienung

    /** Fire-TV-Tasten auf die webOS-Codes der Oberflaeche abbilden; 0 = dem System ueberlassen. */
    private static int webCode(int key) {
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_LEFT: return 37;
            case KeyEvent.KEYCODE_DPAD_UP: return 38;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return 39;
            case KeyEvent.KEYCODE_DPAD_DOWN: return 40;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER: return 13;
            case KeyEvent.KEYCODE_BACK: return 461;
            case KeyEvent.KEYCODE_DEL: return 8;
            case KeyEvent.KEYCODE_ESCAPE: return 27;
            case KeyEvent.KEYCODE_MEDIA_PLAY: return 415;
            case KeyEvent.KEYCODE_MEDIA_PAUSE: return 19;
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: return 404;   // voriger / zuletzt gesehener Sender
            case KeyEvent.KEYCODE_MEDIA_STOP: return 413;
            case KeyEvent.KEYCODE_MEDIA_REWIND: return 412;
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD: return 417;
            case KeyEvent.KEYCODE_PROG_RED: return 403;
            case KeyEvent.KEYCODE_PROG_GREEN: return 404;
            case KeyEvent.KEYCODE_PROG_YELLOW: return 405;
            case KeyEvent.KEYCODE_PROG_BLUE: return 406;
            case KeyEvent.KEYCODE_CHANNEL_UP: return 427;
            case KeyEvent.KEYCODE_CHANNEL_DOWN: return 428;
            case KeyEvent.KEYCODE_INFO: return 457;
            case KeyEvent.KEYCODE_MENU: return 93;                // oeffnet das Zusatzmenue
            default:
                if (key >= KeyEvent.KEYCODE_0 && key <= KeyEvent.KEYCODE_9) return 48 + key - KeyEvent.KEYCODE_0;
                return 0;
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent ev) {
        int code = webCode(ev.getKeyCode());
        if (code == 0) return super.dispatchKeyEvent(ev);
        if (ev.getAction() == KeyEvent.ACTION_DOWN) js("window.__key && window.__key(" + code + ")");
        return true;
    }

    // ------------------------------------------------------------------ Lebenszyklus

    // Die WebView meldet "visibilitychange" selbst: die Oberflaeche stoppt und startet den Sender.
    @Override
    protected void onStop() {
        releasePlayer();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        releasePlayer();
        web.destroy();
        super.onDestroy();
    }
}
