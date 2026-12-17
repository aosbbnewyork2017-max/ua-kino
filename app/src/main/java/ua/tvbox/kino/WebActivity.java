package ua.tvbox.kino;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Відкриває сайт у WebView.
 * Телефон/планшет: звичайний дотик + панель кнопок зверху.
 * Приставка з пультом: стрілки рухають курсор, OK — клік, BACK — назад,
 * Play/Pause — пауза відео.
 */
public class WebActivity extends Activity {

    static final String EXTRA_URL = "url";

    private static final String DESKTOP_UA =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    private FrameLayout root;
    private LinearLayout content;
    private WebView web;
    private CursorView cursor;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private boolean touchMode;
    private float cx;
    private float cy;

    private final WebChromeClient chrome = new WebChromeClient() {
        @Override
        public void onShowCustomView(View view, CustomViewCallback callback) {
            if (customView != null) {
                callback.onCustomViewHidden();
                return;
            }
            customView = view;
            customCallback = callback;
            content.setVisibility(View.GONE);
            root.addView(view, 0, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            if (touchMode) {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                getWindow().getDecorView().setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            }
        }

        @Override
        public void onHideCustomView() {
            if (customView == null) {
                return;
            }
            root.removeView(customView);
            customView = null;
            if (customCallback != null) {
                customCallback.onCustomViewHidden();
                customCallback = null;
            }
            content.setVisibility(View.VISIBLE);
            if (touchMode) {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
                getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
            }
        }
    };

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        boolean tvUi = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_TYPE_MASK)
                == Configuration.UI_MODE_TYPE_TELEVISION;
        touchMode = getPackageManager().hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) && !tvUi;

        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        root.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (touchMode) {
            LinearLayout bar = new LinearLayout(this);
            bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setBackgroundColor(0xFF101820);
            bar.addView(makeButton("◄ Назад", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    goBack();
                }
            }));
            bar.addView(makeButton("⟳ Оновити", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    web.reload();
                }
            }));
            bar.addView(makeButton("⌂ Список", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    finish();
                }
            }));
            content.addView(bar, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        web = new WebView(this);
        content.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        cursor = new CursorView(this);
        cursor.setVisibility(touchMode ? View.INVISIBLE : View.VISIBLE);
        root.addView(cursor, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        if (touchMode) {
            s.setSupportZoom(true);
            s.setBuiltInZoomControls(true);
            s.setDisplayZoomControls(false);
        } else {
            s.setUserAgentString(DESKTOP_UA);
            s.setUseWideViewPort(true);
            s.setLoadWithOverviewMode(true);
        }

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !isWebUrl(request.getUrl().toString());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return !isWebUrl(url);
            }
        });
        web.setWebChromeClient(chrome);

        String url = getIntent().getStringExtra(EXTRA_URL);
        if (url == null || url.isEmpty()) {
            finish();
            return;
        }
        web.loadUrl(url);

        root.post(new Runnable() {
            @Override
            public void run() {
                cx = root.getWidth() / 2f;
                cy = root.getHeight() / 2f;
                cursor.moveTo(cx, cy);
            }
        });
        if (!touchMode) {
            Toast.makeText(this, "Стрілки — курсор, OK — клік, BACK — назад", Toast.LENGTH_LONG).show();
        }
    }

    private TextView makeButton(String text, View.OnClickListener listener) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(17);
        t.setGravity(Gravity.CENTER);
        int pad = Math.round(12 * getResources().getDisplayMetrics().density);
        t.setPadding(pad, pad, pad, pad);
        t.setOnClickListener(listener);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return t;
    }

    private static boolean isWebUrl(String url) {
        return url != null && (url.startsWith("http://") || url.startsWith("https://"));
    }

    @Override
    protected void onPause() {
        super.onPause();
        web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onDestroy() {
        root.removeAllViews();
        web.destroy();
        super.onDestroy();
    }

    // ---------------------------------------------------------------- керування

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (touchMode && ev.getActionMasked() == MotionEvent.ACTION_DOWN
                && cursor.getVisibility() == View.VISIBLE) {
            cursor.setVisibility(View.INVISIBLE);
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    public void onBackPressed() {
        goBack();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (down) {
                    cursor.setVisibility(View.VISIBLE);
                    moveCursor(key, event.getRepeatCount());
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                if (cursor.getVisibility() != View.VISIBLE) {
                    return super.dispatchKeyEvent(event);
                }
                if (down && event.getRepeatCount() == 0) {
                    click();
                }
                return true;
            case KeyEvent.KEYCODE_BACK:
                if (down) {
                    goBack();
                }
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_PLAY:
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
                if (down) {
                    runJs("var v=document.querySelector('video');"
                            + "if(v){if(v.paused){v.play();}else{v.pause();}}");
                }
                return true;
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                if (down) {
                    runJs("var v=document.querySelector('video');if(v){v.currentTime+=15;}");
                }
                return true;
            case KeyEvent.KEYCODE_MEDIA_REWIND:
                if (down) {
                    runJs("var v=document.querySelector('video');if(v){v.currentTime-=15;}");
                }
                return true;
            default:
                return super.dispatchKeyEvent(event);
        }
    }

    private void goBack() {
        if (customView != null) {
            chrome.onHideCustomView();
        } else if (web.canGoBack()) {
            web.goBack();
        } else {
            finish();
        }
    }

    private void runJs(String js) {
        web.evaluateJavascript(js, null);
    }

    private void moveCursor(int key, int repeat) {
        int step = 24 + Math.min(repeat, 15) * 6;
        float w = root.getWidth();
        float h = root.getHeight();
        int scrollX = 0;
        int scrollY = 0;
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_UP:
                cy -= step;
                if (cy <= 4) {
                    scrollY = -step * 3;
                }
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                cy += step;
                if (cy >= h - 4) {
                    scrollY = step * 3;
                }
                break;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                cx -= step;
                if (cx <= 4) {
                    scrollX = -step * 3;
                }
                break;
            default:
                cx += step;
                if (cx >= w - 4) {
                    scrollX = step * 3;
                }
                break;
        }
        cx = Math.max(0, Math.min(w - 1, cx));
        cy = Math.max(0, Math.min(h - 1, cy));
        cursor.moveTo(cx, cy);
        if (customView == null && (scrollX != 0 || scrollY != 0)) {
            web.scrollBy(scrollX, scrollY);
        }
    }

    private void click() {
        View target;
        float x;
        float y;
        if (customView != null) {
            target = customView;
            x = cx;
            y = cy;
        } else {
            target = web;
            x = cx - content.getLeft() - web.getLeft();
            y = cy - content.getTop() - web.getTop();
        }
        long now = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent up = MotionEvent.obtain(now, now + 60, MotionEvent.ACTION_UP, x, y, 0);
        target.dispatchTouchEvent(down);
        target.dispatchTouchEvent(up);
        down.recycle();
        up.recycle();
    }

    // ---------------------------------------------------------------- курсор

    private static final class CursorView extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path arrow = new Path();
        private float x;
        private float y;

        CursorView(Context context) {
            super(context);
            fill.setColor(0xFFFFFFFF);
            fill.setStyle(Paint.Style.FILL);
            stroke.setColor(0xFF000000);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(3f);
            setFocusable(false);
            setClickable(false);
        }

        void moveTo(float newX, float newY) {
            x = newX;
            y = newY;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            arrow.reset();
            arrow.moveTo(x, y);
            arrow.lineTo(x, y + 36);
            arrow.lineTo(x + 10, y + 27);
            arrow.lineTo(x + 18, y + 42);
            arrow.lineTo(x + 25, y + 38);
            arrow.lineTo(x + 17, y + 24);
            arrow.lineTo(x + 30, y + 24);
            arrow.close();
            canvas.drawPath(arrow, fill);
            canvas.drawPath(arrow, stroke);
        }
    }
}
