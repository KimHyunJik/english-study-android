package io.github.kimhyunjik.englishstudy;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.ByteArrayInputStream;
import java.io.IOException;

public final class MainActivity extends Activity {
    private WebView web;
    private UpdateManager updater;

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.WHITE);
        getWindow().setNavigationBarColor(Color.WHITE);
        web = new WebView(this);
        web.setBackgroundColor(Color.WHITE);
        // Insets keep controls out of status/navigation bars on Android 15+.
        if (android.os.Build.VERSION.SDK_INT >= 30) web.setOnApplyWindowInsetsListener((view, insets) -> {
            android.graphics.Insets safe = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                    | android.view.WindowInsets.Type.displayCutout() | android.view.WindowInsets.Type.ime());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::handleBack);
        }
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        updater = new UpdateManager(this);
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface public void checkUpdate() { runOnUiThread(() -> updater.check(true)); }
            @JavascriptInterface public String appVersion() { return BuildConfig.VERSION_NAME; }
        }, "NativeApp");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !isLocal(request.getUrl());
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (!isLocal(uri)) return empty(403);
                String path = uri.getPath();
                if (path == null || path.contains("..") || path.contains("\\")) return empty(403);
                if (path.equals("/")) path = "/index.html";
                String mime = path.endsWith(".css") ? "text/css" : path.endsWith(".js") ? "application/javascript"
                        : path.endsWith(".json") ? "application/json" : path.endsWith(".svg") ? "image/svg+xml" : "text/html";
                try { return new WebResourceResponse(mime, "UTF-8", getAssets().open(path.substring(1))); }
                catch (IOException e) { return empty(404); }
            }
        });
        setContentView(web);
        web.loadUrl("https://study.local/index.html");
        web.postDelayed(() -> { if (!isFinishing()) updater.check(false); }, 1800);
    }

    private static boolean isLocal(Uri uri) {
        return "https".equals(uri.getScheme()) && "study.local".equals(uri.getHost());
    }
    private static WebResourceResponse empty(int status) {
        return new WebResourceResponse("text/plain", "UTF-8", status, status == 404 ? "Not Found" : "Forbidden",
                java.util.Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
    }
    @Override protected void onResume() { super.onResume(); if (updater != null) updater.resumeInstall(); }
    // Android 13+ uses the registered dispatcher; this is only the legacy path.
    @SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed() { handleBack(); }
    private void handleBack() {
        web.evaluateJavascript("window.studyBack ? window.studyBack() : false", value -> {
            if (!"true".equals(value)) new AlertDialog.Builder(this).setMessage("학습을 마칠까요? 작성한 내용은 기기에 저장돼요.")
                    .setNegativeButton("계속 학습", null).setPositiveButton("종료", (d,w) -> finish()).show();
        });
    }
    @Override protected void onDestroy() {
        if (updater != null) updater.close();
        if (web != null) { web.removeJavascriptInterface("NativeApp"); web.destroy(); }
        super.onDestroy();
    }
}
