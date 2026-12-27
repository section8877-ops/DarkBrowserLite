package com.darkseries.browser;

import android.app.Activity;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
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

public class MainActivity extends Activity {
    private static final String HOME_URL = "https://m.duckduckgo.com/";

    private LinearLayout topBar;
    private FrameLayout webContainer;
    private WebView webView;
    private EditText etUrl;
    private ProgressBar progressBar;
    private TextView tvStatus;
    private Button btnImg;

    private boolean blockImages = false;
    private boolean barsHidden = false;
    private int blockedCount = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        topBar = findViewById(R.id.topBar);
        webContainer = findViewById(R.id.webContainer);
        etUrl = findViewById(R.id.etUrl);
        progressBar = findViewById(R.id.progressBar);
        tvStatus = findViewById(R.id.tvStatus);
        btnImg = findViewById(R.id.btnImg);

        Button btnBack = findViewById(R.id.btnBack);
        Button btnFwd = findViewById(R.id.btnFwd);
        Button btnGo = findViewById(R.id.btnGo);
        Button btnClean = findViewById(R.id.btnClean);

        initWebView();

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (webView != null && webView.canGoBack()) webView.goBack();
            }
        });
        btnFwd.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (webView != null && webView.canGoForward()) webView.goForward();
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
                    (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                    loadInputUrl();
                    return true;
                }
                return false;
            }
        });
        btnImg.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                blockImages = !blockImages;
                if (webView != null) {
                    webView.getSettings().setLoadsImagesAutomatically(!blockImages);
                    webView.getSettings().setBlockNetworkImage(blockImages);
                    webView.reload();
                }
                btnImg.setText(blockImages ? "NO-IMG" : "IMG");
                updateStatus("이미지 차단 " + (blockImages ? "ON" : "OFF"));
            }
        });
        btnClean.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                cleanCacheNow(true);
            }
        });

        String restoreUrl = (savedInstanceState != null) ? savedInstanceState.getString("last_url", HOME_URL) : HOME_URL;
        webView.loadUrl(restoreUrl);
    }

    private void initWebView() {
        webView = new WebView(this);
        webContainer.removeAllViews();
        webContainer.addView(webView, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(false);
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

        webView.setOnTouchListener(new View.OnTouchListener() {
            private float startY = 0f;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                int action = event.getAction();
                if (action == MotionEvent.ACTION_DOWN) {
                    startY = event.getY();
                } else if (action == MotionEvent.ACTION_MOVE) {
                    float dy = event.getY() - startY;
                    if (dy < -40f && !barsHidden) {
                        setAllBarsHidden(true);
                        startY = event.getY();
                    } else if (dy > 40f && barsHidden) {
                        setAllBarsHidden(false);
                        startY = event.getY();
                    }
                }
                return false;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress >= 100) {
                    progressBar.setVisibility(View.GONE);
                } else {
                    progressBar.setVisibility(View.VISIBLE);
                    progressBar.setProgress(newProgress);
                }
            }
        });

        webView.setWebViewClient(new WebViewClient() {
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
                etUrl.setText(url);
                injectAdHideCss(view);
                updateStatus("차단 " + blockedCount + "건 · 자동정리 준비됨");
            }
        });
    }

    private void setAllBarsHidden(boolean hidden) {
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
        if (raw.isEmpty()) return;
        String target;
        if (raw.startsWith("http://") || raw.startsWith("https://")) {
            target = raw;
        } else if (raw.contains(".") && !raw.contains(" ")) {
            target = "https://" + raw;
        } else {
            target = "https://m.duckduckgo.com/?q=" + Uri.encode(raw);
        }
        webView.loadUrl(target);
    }

    private void cleanCacheNow(boolean keepSession) {
        if (webView != null) {
            webView.clearCache(true);
            if (!keepSession) webView.clearHistory();
        }
        try {
            deleteDir(getCacheDir());
        } catch (Exception ignored) {}
        updateStatus("캐시 정리 완료");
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
                tvStatus.setText(msg + (blockImages ? " · IMG OFF" : ""));
            }
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null && webView.getUrl() != null) {
            outState.putString("last_url", webView.getUrl());
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        cleanCacheNow(true);
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webContainer.removeAllViews();
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (barsHidden) {
            setAllBarsHidden(false);
        } else if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
