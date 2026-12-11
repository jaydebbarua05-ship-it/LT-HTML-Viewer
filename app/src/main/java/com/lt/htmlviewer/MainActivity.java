
package com.lt.htmlviewer;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.os.Build;
import android.provider.OpenableColumns;
import android.provider.DocumentsContract;
import android.view.Gravity;
import android.widget.*;
import android.graphics.Color;
import android.text.InputType;
import android.webkit.MimeTypeMap;

import java.io.*;

public class MainActivity extends Activity {

    private EditText editor;
    private Uri openedUri;
    private String fileName = "index.html";
    private LinearLayout root;
    private boolean previewMode = false;
    private WebViewHolder preview;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        openIncomingFile(getIntent());
        showEditor();
    }

    private void openIncomingFile(Intent intent) {
        if (intent == null) return;

        Uri uri = intent.getData();

        if (uri == null && Intent.ACTION_SEND.equals(intent.getAction())) {
            if (Build.VERSION.SDK_INT >= 33) {
                uri = intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class);
            } else {
                uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            }
        }

        if (uri == null) return;

        openedUri = uri;

        try {
            getContentResolver().takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION |
                     Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            );
        } catch (Exception ignored) {}

        fileName = getFileName(uri);
    }

    private String getFileName(Uri uri) {
        String name = "index.html";
        try (android.database.Cursor c =
             getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) name = c.getString(i);
            }
        } catch (Exception ignored) {}
        return name;
    }

    private String readFile(Uri uri) throws Exception {
        StringBuilder text = new StringBuilder();
        try (InputStream in = getContentResolver().openInputStream(uri);
             BufferedReader reader = new BufferedReader(
                 new InputStreamReader(in, "UTF-8"))) {
            String line;
            while ((line = reader.readLine()) != null) {
                text.append(line).append("\n");
            }
        }
        return text.toString();
    }

    private void showEditor() {
        previewMode = false;

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(12, 12, 12, 12);
        root.setBackgroundColor(Color.rgb(16, 21, 37));

        TextView title = new TextView(this);
        title.setText("LT HTML Viewer - Source Editor");
        title.setTextColor(Color.CYAN);
        title.setTextSize(20);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        editor = new EditText(this);
        editor.setTextColor(Color.WHITE);
        editor.setHintTextColor(Color.LTGRAY);
        editor.setHint("HTML source code");
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setInputType(InputType.TYPE_CLASS_TEXT |
                            InputType.TYPE_TEXT_FLAG_MULTI_LINE |
                            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editor.setTypeface(android.graphics.Typeface.MONOSPACE);
        editor.setTextSize(13);
        editor.setPadding(12, 12, 12, 12);
        editor.setBackgroundColor(Color.rgb(28, 37, 58));

        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(
            -1, 0, 1
        );
        ep.setMargins(0, 12, 0, 12);
        root.addView(editor, ep);

        Button save = new Button(this);
        save.setText("Save HTML");
        save.setOnClickListener(v -> saveFile());
        root.addView(save);

        Button run = new Button(this);
        run.setText("Run / View");
        run.setOnClickListener(v -> showPreview());
        root.addView(run);

        setContentView(root);

        if (openedUri != null) {
            try {
                editor.setText(readFile(openedUri));
            } catch (Exception e) {
                editor.setText("File could not be opened:\n" + e.getMessage());
            }
        }
    }

    private void saveFile() {
        if (openedUri == null) {
            Toast.makeText(this, "पहले HTML फाइल खोलें", Toast.LENGTH_LONG).show();
            return;
        }

        try (OutputStream out =
             getContentResolver().openOutputStream(openedUri, "wt")) {
            if (out == null) throw new Exception("Write permission unavailable");
            out.write(editor.getText().toString().getBytes("UTF-8"));
            out.flush();
            Toast.makeText(this, "HTML फाइल सेव हो गई", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this,
                "Save नहीं हुआ। फाइल की Write permission जाँचें।",
                Toast.LENGTH_LONG).show();
        }
    }

    private void showPreview() {
        previewMode = true;

        android.webkit.WebView web = new android.webkit.WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setBackgroundColor(Color.WHITE);

        String html = editor.getText().toString();
        web.loadDataWithBaseURL(
            openedUri != null ? openedUri.toString() : "file:///android_asset/",
            html,
            "text/html",
            "UTF-8",
            null
        );

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);

        Button back = new Button(this);
        back.setText("Back to Editor");
        back.setOnClickListener(v -> showEditor());

        layout.addView(back);
        layout.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));

        setContentView(layout);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openIncomingFile(intent);
        showEditor();
    }

    @Override
    public void onBackPressed() {
        if (previewMode) {
            showEditor();
        } else {
            super.onBackPressed();
        }
    }
}
