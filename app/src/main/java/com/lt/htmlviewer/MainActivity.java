
package com.lt.htmlviewer;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebChromeClient;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import android.app.DownloadManager;
import android.os.Environment;
import android.webkit.URLUtil;
import android.content.Context;

import java.io.InputStream;
import java.io.OutputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;

public class MainActivity extends Activity {

    private EditText editor;
    private Uri openedUri;
    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        openIncomingFile(getIntent());
        showEditor();
    }

    private void openIncomingFile(Intent intent) {
        if (intent == null) return;

        Uri uri = intent.getData();

        if (uri == null &&
            Intent.ACTION_SEND.equals(intent.getAction())) {
            Object stream = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (stream instanceof Uri) uri = (Uri) stream;
        }

        if (uri != null) {
            openedUri = uri;
        }
    }

    private void showEditor() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(16, 16, 16, 16);

        editor = new EditText(this);
        editor.setGravity(0x03);
        editor.setTextSize(14);
        editor.setHint("यहाँ HTML कोड दिखाई देगा...");
        layout.addView(editor, new LinearLayout.LayoutParams(-1, 0, 1));

        Button save = new Button(this);
        save.setText("Download HTML");
        save.setOnClickListener(v -> downloadHTML());
        layout.addView(save);

        Button preview = new Button(this);
        preview.setText("Run / View");
        preview.setOnClickListener(v -> showPreview());
        layout.addView(preview);

        setContentView(layout);

        if (openedUri != null) readFile();
    }

    private void readFile() {
        try (InputStream in = getContentResolver().openInputStream(openedUri);
             BufferedReader reader = new BufferedReader(
                 new InputStreamReader(in, "UTF-8"))) {

            StringBuilder text = new StringBuilder();
            String line;

            while ((line = reader.readLine()) != null) {
                text.append(line).append("\n");
            }

            editor.setText(text.toString());

        } catch (Exception e) {
            Toast.makeText(this, "File open नहीं हुई", Toast.LENGTH_LONG).show();
        }
    }

    private void downloadHTML() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/html");
        intent.putExtra(Intent.EXTRA_TITLE, "index.html");
        startActivityForResult(intent, 1001);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == 1001 && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();

            try (OutputStream out = getContentResolver().openOutputStream(uri);
                 OutputStreamWriter writer = new OutputStreamWriter(out, "UTF-8")) {

                writer.write(editor.getText().toString());
                writer.flush();

                Toast.makeText(this, "HTML Downloaded Successfully!", Toast.LENGTH_LONG).show();

            } catch (Exception e) {
                Toast.makeText(this, "Download नहीं हुआ: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
            }
        }
    }

    private void showPreview() {
        webView = new WebView(this);

        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setAllowFileAccess(true);
        webView.getSettings().setJavaScriptCanOpenWindowsAutomatically(true);
        webView.getSettings().setSupportMultipleWindows(true);

        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient());

        webView.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void download(String html) {
                runOnUiThread(() -> downloadHTML());
            }
        }, "Android");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);

        Button back = new Button(this);
        back.setText("Back to Editor");
        back.setOnClickListener(v -> {
            webView = null;
            showEditor();
        });

        layout.addView(back);
        layout.addView(webView, new LinearLayout.LayoutParams(-1, 0, 1));

        setContentView(layout);

        webView.loadDataWithBaseURL(
            openedUri != null ? openedUri.toString() : "https://localhost/",
            editor.getText().toString(),
            "text/html",
            "UTF-8",
            null
        );
    }

    @Override
    public void onBackPressed() {
        if (webView != null) {
            webView = null;
            showEditor();
        } else {
            super.onBackPressed();
        }
    }
}
