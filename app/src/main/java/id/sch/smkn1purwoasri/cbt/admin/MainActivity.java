package id.sch.smkn1purwoasri.cbt.admin;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.text.InputType;
import android.view.Gravity;
import android.webkit.CookieManager;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private static final String URL_ONLINE = "https://jamils80.github.io/cbt-smeksapur/admin.html";
    private static final String URL_OFFLINE_DOMAIN = "http://cbt.smeksapur.local/cbt/proktor-lan.html";
    private static final String DEFAULT_IP_OFFLINE = "192.172.3.200";

    private WebView webView;
    private SharedPreferences prefs;
    private long backPressedTime = 0;
    private ValueCallback<Uri[]> fileUploadCallback;

    private final ActivityResultLauncher<Intent> filePickerLauncher =
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (fileUploadCallback == null) return;
            Uri[] results = null;
            if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                String dataString = result.getData().getDataString();
                if (dataString != null) {
                    results = new Uri[]{Uri.parse(dataString)};
                }
            }
            fileUploadCallback.onReceiveValue(results);
            fileUploadCallback = null;
        });

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences("CBT_ADMIN_MODE_PREFS", MODE_PRIVATE);

        FrameLayout rootLayout = new FrameLayout(this);
        webView = new WebView(this);
        rootLayout.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        // Tombol Melayang Ganti Mode di Pojok Kiri Bawah
        Button btnSwitch = new Button(this);
        btnSwitch.setText("⇄ Mode");
        btnSwitch.setTextSize(11f);
        btnSwitch.setTextColor(Color.WHITE);
        btnSwitch.setBackgroundColor(Color.parseColor("#CC1E3A8A"));
        btnSwitch.setPadding(24, 8, 24, 8);
        FrameLayout.LayoutParams btnParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        btnParams.gravity = Gravity.BOTTOM | Gravity.START;
        btnParams.setMargins(24, 0, 0, 24);
        rootLayout.addView(btnSwitch, btnParams);

        setContentView(rootLayout);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        webView.clearCache(true);

        webView.setWebViewClient(new WebViewClient());

        // Mendukung upload bank soal / import data dari HP Admin
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> filePathCallback, FileChooserParams fileChooserParams) {
                if (fileUploadCallback != null) {
                    fileUploadCallback.onReceiveValue(null);
                }
                fileUploadCallback = filePathCallback;
                Intent intent = fileChooserParams.createIntent();
                try {
                    filePickerLauncher.launch(intent);
                } catch (Exception e) {
                    fileUploadCallback = null;
                    return false;
                }
                return true;
            }
        });

        // Mendukung unduh rekap nilai & kartu peserta dari HP Admin
        webView.setDownloadListener((url, userAgent, contentDisposition, mimeType, contentLength) -> {
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setMimeType(mimeType);
            request.addRequestHeader("cookie", CookieManager.getInstance().getCookie(url));
            request.addRequestHeader("User-Agent", userAgent);
            request.setTitle(URLUtil.guessFileName(url, contentDisposition, mimeType));
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, URLUtil.guessFileName(url, contentDisposition, mimeType));
            DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            if (dm != null) {
                dm.enqueue(request);
                Toast.makeText(this, "Mengunduh file ke folder Download...", Toast.LENGTH_SHORT).show();
            }
        });

        btnSwitch.setOnClickListener(v -> tampilkanDialogPilihMode());
        tampilkanDialogPilihMode();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack();
                } else if (System.currentTimeMillis() - backPressedTime < 2000) {
                    finish();
                } else {
                    backPressedTime = System.currentTimeMillis();
                    Toast.makeText(MainActivity.this, "Tekan kembali sekali lagi untuk keluar", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void tampilkanDialogPilihMode() {
        String savedIp = prefs.getString("custom_ip_offline", DEFAULT_IP_OFFLINE);
        String[] pilihan = {
            "🌐 Mode Online (Internet / GitHub)",
            "📡 Mode Offline LAN (cbt.smeksapur.local)",
            "🔌 Mode Offline IP (" + savedIp + ")",
            "⚙️ Ubah IP Address Server Offline"
        };

        new AlertDialog.Builder(this)
            .setTitle("Pilih Server Admin / Proktor CBT")
            .setCancelable(false)
            .setItems(pilihan, (dialog, which) -> {
                if (which == 0) {
                    muatServer(URL_ONLINE);
                } else if (which == 1) {
                    muatServer(URL_OFFLINE_DOMAIN);
                } else if (which == 2) {
                    muatServer(formatUrlAdmin(savedIp));
                } else if (which == 3) {
                    tampilkanDialogInputIP(savedIp);
                }
            })
            .show();
    }

    private void tampilkanDialogInputIP(String currentIp) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 24, 50, 12);

        final EditText inputIp = new EditText(this);
        inputIp.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        inputIp.setHint("Contoh: 192.172.3.200 atau 192.168.1.10/cbt");
        inputIp.setText(currentIp);
        inputIp.setSelection(currentIp.length());
        layout.addView(inputIp);

        new AlertDialog.Builder(this)
            .setTitle("Pengaturan IP Server Offline")
            .setMessage("Masukkan IP Address atau alamat folder server lokal:")
            .setView(layout)
            .setCancelable(false)
            .setPositiveButton("Simpan & Hubungkan", (d, w) -> {
                String ipBaru = inputIp.getText().toString().trim();
                if (ipBaru.isEmpty()) ipBaru = DEFAULT_IP_OFFLINE;
                prefs.edit().putString("custom_ip_offline", ipBaru).apply();
                Toast.makeText(this, "IP Server disimpan: " + ipBaru, Toast.LENGTH_SHORT).show();
                muatServer(formatUrlAdmin(ipBaru));
            })
            .setNegativeButton("Batal", (d, w) -> tampilkanDialogPilihMode())
            .show();
    }

    private String formatUrlAdmin(String rawIp) {
        String clean = rawIp.replaceFirst("^https?://", "").replaceAll("/+$", "");
        if (clean.endsWith(".html")) return "http://" + clean;
        return "http://" + clean + "/proktor-lan.html";
    }

    private void muatServer(String url) {
        webView.clearCache(true);
        webView.loadUrl(url);
    }
}
