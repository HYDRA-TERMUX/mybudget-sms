package com.mybudget.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;

public class MainActivity extends Activity {
    private static final int RQ_PERM = 11, RQ_FILE = 55, RQ_LOCK = 77;
    private WebView web;
    private ValueCallback<Uri[]> fileCb;
    private String lockPurpose = "unlock";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Reminders.channel(this);
        web = new WebView(this);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setSupportZoom(false);
        s.setTextZoom(100);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, android.webkit.WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("file".equals(u.getScheme())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsAlert(WebView v, String url, String msg, final JsResult r) {
                new AlertDialog.Builder(MainActivity.this).setMessage(msg).setCancelable(false)
                    .setPositiveButton(android.R.string.ok, (d, w) -> r.confirm()).show();
                return true;
            }
            @Override
            public boolean onJsConfirm(WebView v, String url, String msg, final JsResult r) {
                new AlertDialog.Builder(MainActivity.this).setMessage(msg).setCancelable(false)
                    .setPositiveButton(android.R.string.ok, (d, w) -> r.confirm())
                    .setNegativeButton(android.R.string.cancel, (d, w) -> r.cancel()).show();
                return true;
            }
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                try { startActivityForResult(p.createIntent(), RQ_FILE); }
                catch (ActivityNotFoundException e) { fileCb = null; return false; }
                return true;
            }
        });
        web.loadUrl("file:///android_asset/index.html");
        Reminders.schedule(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        js("try{pull();scanNow()}catch(e){}");
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("(window.goBack&&goBack())?'1':'0'", v -> {
            if (v == null || !v.contains("1")) MainActivity.super.onBackPressed();
        });
    }

    @Override
    protected void onActivityResult(int rq, int rc, Intent data) {
        super.onActivityResult(rq, rc, data);
        if (rq == RQ_FILE && fileCb != null) {
            fileCb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(rc, data));
            fileCb = null;
        } else if (rq == RQ_LOCK) {
            js("try{verified(" + (rc == RESULT_OK ? "true" : "false") + ",'" + lockPurpose + "')}catch(e){}");
        }
    }

    @Override
    public void onRequestPermissionsResult(int rq, String[] perms, int[] res) {
        super.onRequestPermissionsResult(rq, perms, res);
        if (rq == RQ_PERM) js("try{scanNow(true)}catch(e){}");
    }

    private void js(final String code) {
        runOnUiThread(() -> { if (web != null) web.evaluateJavascript(code, null); });
    }

    private boolean has(String p) {
        return Build.VERSION.SDK_INT < 23 || checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean smsAllowed() {
        return has(Manifest.permission.READ_SMS) && has(Manifest.permission.RECEIVE_SMS);
    }

    private void askPermissions() {
        if (Build.VERSION.SDK_INT < 23) return;
        final List<String> need = new ArrayList<String>();
        if (!has(Manifest.permission.READ_SMS)) need.add(Manifest.permission.READ_SMS);
        if (!has(Manifest.permission.RECEIVE_SMS)) need.add(Manifest.permission.RECEIVE_SMS);
        if (Build.VERSION.SDK_INT >= 33 && !has("android.permission.POST_NOTIFICATIONS")) need.add("android.permission.POST_NOTIFICATIONS");
        if (need.isEmpty()) return;
        runOnUiThread(() -> requestPermissions(need.toArray(new String[0]), RQ_PERM));
    }

    private static final long WINDOW = 35L * 24 * 3600 * 1000;
    private static final int MAX_ROWS = 600;

    /** Reads the inbox for anything newer than the last acknowledged message. */
    private String scanInbox() {
        long last = Store.upto(this), top = last;
        StringBuilder items = new StringBuilder(), skipped = new StringBuilder();
        int ni = 0, ns = 0, rows = 0;
        Cursor c = null;
        try {
            c = getContentResolver().query(Uri.parse("content://sms/inbox"),
                new String[]{"_id", "address", "body", "date"},
                "_id > ? AND date > ?", new String[]{String.valueOf(last), String.valueOf(System.currentTimeMillis() - WINDOW)},
                "_id ASC");
            if (c != null) {
                while (c.moveToNext() && rows < MAX_ROWS) {
                    rows++;
                    long id = c.getLong(0);
                    String from = c.getString(1), body = c.getString(2);
                    long ts = c.getLong(3);
                    if (id > top) top = id;
                    if (body == null) continue;
                    Parser.Tx x = Parser.parse(body, from);
                    if (x != null) {
                        if (ni++ > 0) items.append(',');
                        items.append(Parser.json(x, body, ts, id));
                    } else if (Parser.looksFinancial(body, from)) {
                        if (ns++ > 0) skipped.append(',');
                        skipped.append(Parser.rawJson(body, ts, id));
                    }
                }
            }
        } catch (Exception e) {
            return "";
        } finally {
            if (c != null) c.close();
        }
        return "{\"items\":[" + items + "],\"skipped\":[" + skipped + "],\"upto\":" + top + "}";
    }

    private class Bridge {
        @JavascriptInterface public String kind() { return "sms"; }

        @JavascriptInterface public void setSms(boolean on) {
            Store.setSmsOn(MainActivity.this, on);
            if (on) askPermissions();
        }

        @JavascriptInterface public String parseSms(String text) {
            Parser.Tx x = Parser.parse(text, null);
            return x == null ? "" : Parser.json(x, text, System.currentTimeMillis(), 0);
        }

        @JavascriptInterface public String getPending() {
            if (!Store.smsOn(MainActivity.this)) return "";
            return Store.takePending(MainActivity.this);
        }

        @JavascriptInterface public String scan() {
            if (!Store.smsOn(MainActivity.this)) return "";
            if (!smsAllowed()) { askPermissions(); return ""; }
            return scanInbox();
        }

        @JavascriptInterface public void ackScan(String upto) {
            try { Store.setUpto(MainActivity.this, Long.parseLong(upto)); } catch (Exception ignored) { }
        }

        @JavascriptInterface public void saveBills(String json) { Store.setBills(MainActivity.this, json); }

        @JavascriptInterface public void schedule() { Reminders.schedule(MainActivity.this); }

        @JavascriptInterface public void notify(String title, String body) { Reminders.notify(MainActivity.this, title, body); }

        @JavascriptInterface public void openSettings() {
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
                } catch (Exception ignored) { }
            });
        }

        @JavascriptInterface public void printPdf() {
            runOnUiThread(() -> {
                try {
                    PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                    pm.print("My Budget report", web.createPrintDocumentAdapter("MyBudget"), new PrintAttributes.Builder().build());
                } catch (Exception ignored) { }
            });
        }

        @JavascriptInterface public void shareCsv(String name, String csv) {
            try {
                String safe = name == null ? "MyBudget.csv" : name.replaceAll("[^A-Za-z0-9._\\-]", "_");
                File dir = new File(getCacheDir(), "reports");
                if (!dir.exists() && !dir.mkdirs()) return;
                File f = new File(dir, safe);
                FileOutputStream o = new FileOutputStream(f);
                o.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
                o.write(csv.getBytes("UTF-8"));
                o.close();
                final Uri u = FileProvider.getUriForFile(MainActivity.this, "com.mybudget.app.reports", f);
                final Intent i = new Intent(Intent.ACTION_SEND).setType("text/csv").putExtra(Intent.EXTRA_STREAM, u)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                runOnUiThread(() -> startActivity(Intent.createChooser(i, "Share report")));
            } catch (Exception ignored) { }
        }

        @JavascriptInterface public void verify(final String purpose) {
            runOnUiThread(() -> {
                lockPurpose = purpose == null ? "unlock" : purpose.replaceAll("[^a-z]", "");
                KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
                Intent i = (km != null && km.isDeviceSecure()) ? km.createConfirmDeviceCredentialIntent("My Budget", "Confirm it is you") : null;
                if (i == null) { js("try{verified('none','" + lockPurpose + "')}catch(e){}"); return; }
                try { startActivityForResult(i, RQ_LOCK); }
                catch (Exception e) { js("try{verified('none','" + lockPurpose + "')}catch(e){}"); }
            });
        }
    }
}
