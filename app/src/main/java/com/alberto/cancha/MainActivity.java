package com.alberto.cancha;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.util.Base64;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {
    private WebView web;
    private WebView printView; // kept alive while the print job runs

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(0x0f, 0x6b, 0x3e));
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Bridge(), "Android");
        setContentView(web);
        if (state != null) web.restoreState(state);
        else web.loadUrl("file:///android_asset/index.html");
    }

    /** Called from JS: Android.pdf(title, html) opens the system dialog to save as PDF. */
    class Bridge {
        @JavascriptInterface
        public void pdf(final String title, final String html) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    printView = new WebView(MainActivity.this);
                    printView.setWebViewClient(new WebViewClient() {
                        @Override
                        public void onPageFinished(WebView view, String url) {
                            PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                            PrintDocumentAdapter ad = view.createPrintDocumentAdapter(title);
                            PrintAttributes attrs = new PrintAttributes.Builder()
                                    .setMediaSize(PrintAttributes.MediaSize.NA_LETTER)
                                    .build();
                            pm.print(title, ad, attrs);
                        }
                    });
                    printView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
                }
            });
        }

        /** Called from JS: Android.shareImage(base64Png, fileName) sends the picture to WhatsApp. */
        @JavascriptInterface
        public void shareImage(final String b64, final String name) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        File dir = new File(getCacheDir(), "share");
                        dir.mkdirs();
                        File[] old = dir.listFiles();
                        if (old != null) for (File o : old) o.delete();
                        String safe = name.replaceAll("[^A-Za-z0-9_-]", "_") + ".png";
                        File f = new File(dir, safe);
                        try (FileOutputStream out = new FileOutputStream(f)) {
                            out.write(Base64.decode(b64, Base64.DEFAULT));
                        }
                        Uri uri = Uri.parse("content://" + ShareProvider.AUTH + "/" + safe);
                        Intent send = new Intent(Intent.ACTION_SEND);
                        send.setType("image/png");
                        send.putExtra(Intent.EXTRA_STREAM, uri);
                        send.setClipData(ClipData.newRawUri("", uri));
                        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        for (String pkg : new String[]{"com.whatsapp", "com.whatsapp.w4b"}) {
                            try {
                                send.setPackage(pkg);
                                startActivity(send);
                                return;
                            } catch (ActivityNotFoundException ignored) { }
                        }
                        send.setPackage(null);
                        startActivity(Intent.createChooser(send, "Enviar día"));
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "No se pudo compartir: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }
            });
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
