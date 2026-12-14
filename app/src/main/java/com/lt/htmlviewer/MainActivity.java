
package com.lt.htmlviewer;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.ValueCallback;
import android.webkit.JavascriptInterface;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.io.OutputStream;
import java.io.OutputStreamWriter;

public class MainActivity extends Activity {

    private WebView webView;
    private FrameLayout rootLayout;
    private FrameLayout fullScreenContainer;

    private View customView;
    private WebChromeClient.CustomViewCallback customViewCallback;

    private ValueCallback<Uri[]> fileCallback;

    private static final int FILE_REQUEST = 1001;
    private static final int SAVE_REQUEST = 1002;

    private String pendingHtml;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        openWebsite();
    }

    private void openWebsite() {

        rootLayout = new FrameLayout(this);

        webView = new WebView(this);

        WebSettings settings = webView.getSettings();

        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportMultipleWindows(false);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setLoadsImagesAutomatically(true);
        settings.setMixedContentMode(
            WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        );

        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        webView.addJavascriptInterface(new DownloadBridge(), "LTAndroid");

        webView.setWebViewClient(new WebViewClient());

        webView.setWebChromeClient(new WebChromeClient() {

            @Override
            public boolean onShowFileChooser(
                WebView view,
                ValueCallback<Uri[]> callback,
                FileChooserParams params
            ) {
                if (fileCallback != null) {
                    fileCallback.onReceiveValue(null);
                }

                fileCallback = callback;

                Intent intent = params.createIntent();

                try {
                    startActivityForResult(intent, FILE_REQUEST);
                } catch (Exception e) {
                    fileCallback = null;
                    Toast.makeText(
                        MainActivity.this,
                        "File chooser नहीं खुला",
                        Toast.LENGTH_SHORT
                    ).show();
                    return false;
                }

                return true;
            }

            @Override
            public void onShowCustomView(
                View view,
                CustomViewCallback callback
            ) {
                if (customView != null) {
                    callback.onCustomViewHidden();
                    return;
                }

                customView = view;
                customViewCallback = callback;

                fullScreenContainer = new FrameLayout(MainActivity.this);

                fullScreenContainer.addView(
                    view,
                    new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                );

                setContentView(fullScreenContainer);

                getWindow().addFlags(
                    WindowManager.LayoutParams.FLAG_FULLSCREEN
                );
            }

            @Override
            public void onHideCustomView() {
                hideFullScreen();
            }
        });

        rootLayout.addView(
            webView,
            new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        );

        setContentView(rootLayout);

        webView.loadUrl("file:///android_asset/index.html");
    }

    private class DownloadBridge {

        @JavascriptInterface
        public void saveHtml(String html) {
            runOnUiThread(() -> {
                pendingHtml = html;

                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("text/html");
                intent.putExtra(Intent.EXTRA_TITLE, "index.html");

                startActivityForResult(intent, SAVE_REQUEST);
            });
        }
    }

    @Override
    protected void onActivityResult(
        int requestCode,
        int resultCode,
        Intent data
    ) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == FILE_REQUEST) {

            if (fileCallback != null) {
                Uri[] results = null;

                if (resultCode == RESULT_OK && data != null) {
                    Uri uri = data.getData();

                    if (uri != null) {
                        results = new Uri[]{uri};
                    }
                }

                fileCallback.onReceiveValue(results);
                fileCallback = null;
            }

        } else if (requestCode == SAVE_REQUEST) {

            if (resultCode == RESULT_OK &&
                data != null &&
                data.getData() != null &&
                pendingHtml != null) {

                try (
                    OutputStream out = getContentResolver()
                        .openOutputStream(data.getData());

                    OutputStreamWriter writer =
                        new OutputStreamWriter(out, "UTF-8")
                ) {
                    writer.write(pendingHtml);
                    writer.flush();

                    Toast.makeText(
                        this,
                        "HTML डाउनलोड हो गई",
                        Toast.LENGTH_LONG
                    ).show();

                } catch (Exception e) {
                    Toast.makeText(
                        this,
                        "Download नहीं हुआ: " + e.getMessage(),
                        Toast.LENGTH_LONG
                    ).show();
                }
            }

            pendingHtml = null;
        }
    }

    private void hideFullScreen() {

        if (customView == null) return;

        if (fullScreenContainer != null) {
            fullScreenContainer.removeAllViews();
        }

        customView = null;

        getWindow().clearFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        );

        setContentView(rootLayout);

        if (customViewCallback != null) {
            customViewCallback.onCustomViewHidden();
            customViewCallback = null;
        }

        fullScreenContainer = null;
    }

    @Override
    public void onBackPressed() {

        if (customView != null) {
            hideFullScreen();
        } else if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {

        if (fileCallback != null) {
            fileCallback.onReceiveValue(null);
            fileCallback = null;
        }

        if (webView != null) {
            webView.destroy();
            webView = null;
        }

        super.onDestroy();
    }
}
