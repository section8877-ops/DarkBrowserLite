package com.darkseries.browser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private static final int MAX_TABS = 4;
    private static final long BAR_TOGGLE_COOLDOWN_MS = 450L;
    private static final long PAGE_JUMP_COOLDOWN_MS = 350L;

    private LinearLayout mainRoot;
    private LinearLayout topBar;
    private FrameLayout webContainer;
    private FrameLayout videoContainer;
    private EditText etUrl;
    private ProgressBar progressBar;
    private TextView tvStatus;
    private Button btnImg;
    private Button btnTabs;
    private Button btnPage;

    private final List<WebView> tabs = new ArrayList<WebView>();
    private int activeTabIndex = -1;

    private View customVideoView;
    private WebChromeClient.CustomViewCallback customVideoCallback;

    private boolean blockImages = false;
    private boolean pageMode = false; // 1P mode: swipe also jumps 1 page (85%)
    private boolean barsHidden = false;
    private long lastBarToggleMs = 0L;
    private long lastPageJumpMs = 0L;
    private int blockedCount = 0;

    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        mainRoot = findViewById(R.id.mainRoot);
        topBar = findViewById(R.id.topBar);
        webContainer = findViewById(R.id.webContainer);
        videoContainer = findViewById(R.id.videoContainer);
        etUrl = findViewById(R.id.etUrl);
        progressBar = findViewById(R.id.progressBar);
        tvStatus = findViewById(R.id.tvStatus);
        btnImg = findViewById(R.id.btnImg);
        btnTabs = findViewById(R.id.btnTabs);
        btnPage = findViewById(R.id.btnPage);

        // Always keep address bar blank on launch
        etUrl.setText("");

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            CookieManager.getInstance().setAcceptCookie(true);
            CookieManager.getInstance().setAcceptThirdPartyCookies(new WebView(this), true);
        }

        Button btnBack = findViewById(R.id.btnBack);
        Button btnFwd = findViewById(R.id.btnFwd);
        Button btnGo = findViewById(R.id.btnGo);
        Button btnNewTab = findViewById(R.id.btnNewTab);
        Button btnClean = findViewById(R.id.btnClean);

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                hideKeyboard();
                WebView cur = getCurrentWebView();
                if (cur != null && cur.canGoBack()) cur.goBack();
            }
        });
        btnFwd.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                hideKeyboard();
                WebView cur = getCurrentWebView();
                if (cur != null && cur.canGoForward()) cur.goForward();
            }
        });
        btnGo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                loadInputUrl();
            }
        });
        etUrl.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_GO ||
                    actionId == EditorInfo.IME_ACTION_DONE ||
                    (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                    loadInputUrl();
                    return true;
                }
                return false;
            }
        });
        btnPage.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                hideKeyboard();
                pageMode = !pageMode;
                btnPage.setTextColor(Color.parseColor(pageMode ? "#7EE787" : "#B0BAC9"));
                btnPage.setBackgroundColor(Color.parseColor(pageMode ? "#1E4620" : "#2D3648"));
                updateStatus("1P 모드 " + (pageMode ? "ON" : "OFF") + " · 탭 " + (activeTabIndex + 1) + "/" + tabs.size());
            }
        });
        btnNewTab.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                hideKeyboard();
                openNewTab(null);
            }
        });
        btnTabs.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                hideKeyboard();
                showTabSwitcherDialog();
            }
        });
        btnImg.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                hideKeyboard();
                blockImages = !blockImages;
                for (WebView wv : tabs) {
                    wv.getSettings().setLoadsImagesAutomatically(!blockImages);
                    wv.getSettings().setBlockNetworkImage(blockImages);
                }
                WebView cur = getCurrentWebView();
                if (cur != null) cur.reload();
                btnImg.setText(blockImages ? "NO-IMG" : "IMG");
                updateStatus("IMG " + (blockImages ? "OFF" : "ON"));
            }
        });
        btnClean.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                hideKeyboard();
                cleanCacheNow(true);
            }
        });

        openNewTab(null);
    }

    private WebView getCurrentWebView() {
        if (activeTabIndex >= 0 && activeTabIndex < tabs.size()) {
            return tabs.get(activeTabIndex);
        }
        return null;
    }

    private void jumpOnePage(WebView wv, boolean down) {
        if (wv == null) return;
        long now = System.currentTimeMillis();
        if (now - lastPageJumpMs < PAGE_JUMP_COOLDOWN_MS) return;
        lastPageJumpMs = now;

        int step = (int) (wv.getHeight() * 0.85f);
        if (step <= 0) step = 600;
        wv.scrollBy(0, down ? step : -step);
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_SCROLL) {
            float vScroll = ev.getAxisValue(MotionEvent.AXIS_VSCROLL);
            if (vScroll != 0f) {
                jumpOnePage(getCurrentWebView(), vScroll < 0f);
                return true;
            }
        }
        return super.dispatchGenericMotionEvent(ev);
    }

    private void openNewTab(String initialUrl) {
        if (tabs.size() >= MAX_TABS) {
            int recycleIdx = (activeTabIndex == 0 && tabs.size() > 1) ? 1 : 0;
            WebView old = tabs.remove(recycleIdx);
            destroySingleWebView(old);
            if (recycleIdx < activeTabIndex) activeTabIndex--;
        }

        WebView wv = createWebView();
        tabs.add(wv);
        switchToTab(tabs.size() - 1);
        etUrl.setText("");
        if (initialUrl != null && initialUrl.length() > 0) {
            wv.loadUrl(initialUrl);
        }
    }

    private void switchToTab(int index) {
        if (index < 0 || index >= tabs.size()) return;
        activeTabIndex = index;
        WebView target = tabs.get(index);
        webContainer.removeAllViews();
        webContainer.addView(target, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        String curUrl = target.getUrl();
        etUrl.setText(curUrl != null ? curUrl : "");
        btnTabs.setText("T:" + (activeTabIndex + 1));
        updateStatus("차단 " + blockedCount + " · 탭 " + (activeTabIndex + 1) + "/" + tabs.size());
    }

    private void closeTab(int index) {
        if (index < 0 || index >= tabs.size()) return;
        if (tabs.size() == 1) {
            WebView only = tabs.get(0);
            only.loadUrl("about:blank");
            etUrl.setText("");
            updateStatus("탭 초기화됨");
            return;
        }
        WebView removed = tabs.remove(index);
        destroySingleWebView(removed);
        int nextIdx = Math.min(index, tabs.size() - 1);
        switchToTab(nextIdx);
    }

    private void showTabSwitcherDialog() {
        final String[] labels = new String[tabs.size() + 1];
        for (int i = 0; i < tabs.size(); i++) {
            WebView wv = tabs.get(i);
            String title = wv.getTitle();
            String url = wv.getUrl();
            String shortName = (title != null && !title.isEmpty()) ? title : ((url != null && !url.isEmpty()) ? url : "빈 탭");
            if (shortName.length() > 28) shortName = shortName.substring(0, 28) + "…";
            String mark = (i == activeTabIndex) ? "[현재] " : "";
            labels[i] = mark + (i + 1) + ". " + shortName;
        }
        labels[tabs.size()] = "+ 새 탭 열기";

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("탭 목록 (최대 " + MAX_TABS + "개)");
        builder.setItems(labels, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface dialog, int which) {
                if (which == tabs.size()) {
                    openNewTab(null);
                } else {
                    switchToTab(which);
                }
            }
        });
        if (tabs.size() > 1) {
            builder.setNeutralButton("현재 탭 닫기", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    closeTab(activeTabIndex);
                }
            });
        }
        builder.setNegativeButton("취소", null);
        builder.show();
    }

    private WebView createWebView() {
        final WebView wv = new WebView(this);
        // NOTE: setLayerType(HARDWARE) removed to reduce scroll ghosting on 2016 Galaxy Tab A
        wv.setVerticalScrollBarEnabled(true);
        wv.setHorizontalScrollBarEnabled(false);
        wv.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            wv.setVerticalScrollbarThumbDrawable(getResources().getDrawable(R.drawable.scrollbar_dark_thumb, getTheme()));
        }

        WebSettings ws = wv.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(false);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setCacheMode(WebSettings.LOAD_DEFAULT);
        ws.setLoadsImagesAutomatically(!blockImages);
        ws.setBlockNetworkImage(blockImages);
        ws.setJavaScriptCanOpenWindowsAutomatically(false);
        ws.setSupportMultipleWindows(false);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        }

        wv.setOnTouchListener(new View.OnTouchListener() {
            private float startY = 0f;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                int action = event.getAction();
                if (action == MotionEvent.ACTION_DOWN) {
                    startY = event.getY();
                } else if (action == MotionEvent.ACTION_MOVE) {
                    float dy = event.getY() - startY;

                    if (pageMode) {
                        if (Math.abs(dy) > 40f) {
                            jumpOnePage(wv, dy < 0f);
                            startY = event.getY();
                            return true;
                        }
                        return false;
                    }

                    long now = System.currentTimeMillis();
                    if (now - lastBarToggleMs < BAR_TOGGLE_COOLDOWN_MS) return false;
                    if (dy < -70f && !barsHidden) {
                        lastBarToggleMs = now;
                        startY = event.getY();
                        uiHandler.post(new Runnable() {
                            @Override public void run() { setAllBarsHidden(true); }
                        });
                    } else if (dy > 70f && barsHidden) {
                        lastBarToggleMs = now;
                        startY = event.getY();
                        uiHandler.post(new Runnable() {
                            @Override public void run() { setAllBarsHidden(false); }
                        });
                    }
                }
                return false;
            }
        });

        wv.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int newProgress) {
                if (view != getCurrentWebView()) return;
                if (newProgress >= 100) {
                    progressBar.setVisibility(View.GONE);
                } else {
                    progressBar.setVisibility(View.VISIBLE);
                    progressBar.setProgress(newProgress);
                }
            }

            @Override public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customVideoView != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                customVideoView = view;
                customVideoCallback = callback;
                mainRoot.setVisibility(View.GONE);
                videoContainer.removeAllViews();
                videoContainer.addView(view, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                videoContainer.setVisibility(View.VISIBLE);
                getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                );
            }

            @Override public void onHideCustomView() {
                videoContainer.removeAllViews();
                videoContainer.setVisibility(View.GONE);
                mainRoot.setVisibility(View.VISIBLE);
                customVideoView = null;
                if (customVideoCallback != null) {
                    customVideoCallback.onCustomViewHidden();
                    customVideoCallback = null;
                }
                setAllBarsHidden(barsHidden);
            }
        });

        wv.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if (url == null) return true;
                if (url.startsWith("http://") || url.startsWith("https://")) return false;
                return true;
            }

            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && request != null) {
                    Uri u = request.getUrl();
                    if (u == null) return true;
                    String scheme = u.getScheme();
                    if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
                        return true;
                    }
                }
                return false;
            }

            @Override public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
                if (AdBlocker.isAdUrl(url)) {
                    blockedCount++;
                    return AdBlocker.emptyResponse();
                }
                return null;
            }

            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && request != null && request.getUrl() != null) {
                    String url = request.getUrl().toString();
                    if (AdBlocker.isAdUrl(url)) {
                        blockedCount++;
                        return AdBlocker.emptyResponse();
                    }
                }
                return null;
            }

            @Override public void onPageFinished(WebView view, String url) {
                injectScrollbarCss(view);
                injectAdHideCss(view);
                if (view == getCurrentWebView()) {
                    updateStatus("차단 " + blockedCount + " · 탭 " + (activeTabIndex + 1) + "/" + tabs.size());
                }
            }
        });

        return wv;
    }

    private void destroySingleWebView(WebView wv) {
        if (wv == null) return;
        webContainer.removeView(wv);
        wv.stopLoading();
        wv.setWebChromeClient(null);
        wv.setWebViewClient(null);
        wv.destroy();
    }

    private void setAllBarsHidden(boolean hidden) {
        if (barsHidden == hidden) return;
        barsHidden = hidden;
        topBar.setVisibility(hidden ? View.GONE : View.VISIBLE);
        tvStatus.setVisibility(hidden ? View.GONE : View.VISIBLE);

        View decor = getWindow().getDecorView();
        if (hidden) {
            decor.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            );
        } else {
            decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private void hideKeyboard() {
        etUrl.clearFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            View tokenView = (getCurrentFocus() != null) ? getCurrentFocus() : etUrl;
            imm.hideSoftInputFromWindow(tokenView.getWindowToken(), 0);
        }
    }

    private void injectScrollbarCss(WebView view) {
        String js =
            "(function(){" +
            "var id='__lite_sb_css__';" +
            "if(document.getElementById(id))return;" +
            "var s=document.createElement('style');s.id=id;" +
            "s.textContent='::-webkit-scrollbar{width:3px!important;height:3px!important;}::-webkit-scrollbar-track{background:transparent!important;}::-webkit-scrollbar-thumb{background:#1c212b!important;border-radius:2px!important;}';" +
            "(document.head||document.documentElement).appendChild(s);" +
            "})();";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            view.evaluateJavascript(js, null);
        } else {
            view.loadUrl("javascript:" + js);
        }
    }

    private void injectAdHideCss(WebView view) {
        String js = AdBlocker.getInjectScript();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            view.evaluateJavascript(js, null);
        } else {
            view.loadUrl("javascript:" + js);
        }
    }

    private void loadInputUrl() {
        String raw = etUrl.getText().toString().trim();
        hideKeyboard();
        if (raw.isEmpty()) return;
        String target;
        if (raw.startsWith("http://") || raw.startsWith("https://")) {
            target = raw;
        } else if (raw.contains(".") && !raw.contains(" ")) {
            target = "https://" + raw;
        } else {
            target = "https://m.duckduckgo.com/?q=" + Uri.encode(raw);
        }
        WebView cur = getCurrentWebView();
        if (cur != null) cur.loadUrl(target);
    }

    private void cleanCacheNow(boolean keepSession) {
        WebView cur = getCurrentWebView();
        if (cur != null) {
            cur.clearCache(true);
            if (!keepSession) cur.clearHistory();
        }
        try {
            deleteDir(getCacheDir());
        } catch (Exception ignored) {}
        updateStatus("정리 완료");
    }

    private static void deleteDir(java.io.File dir) {
        if (dir == null || !dir.exists()) return;
        java.io.File[] list = dir.listFiles();
        if (list != null) {
            for (java.io.File f : list) {
                if (f.isDirectory()) deleteDir(f);
                else f.delete();
            }
        }
    }

    private void updateStatus(final String msg) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                String p = pageMode ? " · 1P" : "";
                String i = blockImages ? " · IMG OFF" : "";
                tvStatus.setText(msg + p + i);
            }
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        cleanCacheNow(true);
    }

    @Override
    protected void onDestroy() {
        for (WebView wv : tabs) {
            destroySingleWebView(wv);
        }
        tabs.clear();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (customVideoView != null) {
            WebView cur = getCurrentWebView();
            if (cur != null && cur.getWebChromeClient() != null) {
                cur.getWebChromeClient().onHideCustomView();
            }
            return;
        }
        if (barsHidden) {
            setAllBarsHidden(false);
            return;
        }
        WebView cur = getCurrentWebView();
        if (cur != null && cur.canGoBack()) {
            cur.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
