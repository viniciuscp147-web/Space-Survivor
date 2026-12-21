package com.viniciuscp147.spacesurvivor;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Message;
import android.view.View;
import android.view.WindowManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.JavascriptInterface;
import android.webkit.WebViewClient;
import org.json.JSONObject;

/**
 * Space Survivor no Android: o jogo (mobile.html, arquivo único com os sons
 * embutidos) roda numa WebView em tela cheia. O progresso fica salvo no
 * aparelho pelo armazenamento do navegador (localStorage / DOM storage).
 */
public class MainActivity extends Activity {

    private WebView webView;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        esconderBarras();

        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setAllowFileAccess(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setSupportZoom(false);
        // O botão "Continuar com o Google" usa a ponte SSAndroid abaixo:
        // abre a página hospedada da conta no navegador do celular (o
        // login do Google não funciona dentro do jogo em file:// nem em
        // WebView embutida), a pessoa entra só com o Google, sem criar
        // senha, e a página devolve a entrada pelo link
        // spacesurvivor://auth, que cai aqui em tratarRetornoGoogle.
        settings.setSupportMultipleWindows(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                // Qualquer página http/https (ex.: a página da conta) abre no
                // navegador do celular; o jogo continua aberto aqui atrás.
                // So a página principal: pedidos internos do Firebase (iframe
                // de autenticação) não são interceptados.
                if (request.isForMainFrame()) {
                    String url = request.getUrl().toString();
                    if (url.startsWith("https://") || url.startsWith("http://")) {
                        abrirNoNavegador(url);
                        return true;
                    }
                }
                return false;
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog,
                                          boolean isUserGesture, Message resultMsg) {
                // window.open do jogo: captura o endereço numa WebView
                // temporária e manda para o navegador do celular.
                WebView temporária = new WebView(MainActivity.this);
                temporária.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                        abrirNoNavegador(request.getUrl().toString());
                        return true;
                    }
                });
                WebView.WebViewTransport transporte =
                        (WebView.WebViewTransport) resultMsg.obj;
                transporte.setWebView(temporária);
                resultMsg.sendToTarget();
                return true;
            }
        });
        webView.addJavascriptInterface(new PonteGoogle(), "SSAndroid");
        webView.setBackgroundColor(0xFF060A12);
        setContentView(webView);

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl("file:///android_asset/mobile.html");
        }
        tratarRetornoGoogle(getIntent());
    }

    /** Ponte do jogo para o login com Google sem senha. */
    public class PonteGoogle {
        @JavascriptInterface
        public void googleLogin(String state) {
            String url = "https://viniciuscp147-web.github.io/Space-Survivor/conta.html"
                    + "?app=android&state=" + Uri.encode(state == null ? "" : state);
            runOnUiThread(() -> abrirNoNavegador(url));
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        tratarRetornoGoogle(intent);
    }

    // Volta da página da conta: spacesurvivor://auth?id_token=...&state=...
    // Entrega a entrada ao jogo, que confere o código e entra com
    // signInWithCredential. O token nunca é registrado em log.
    private void tratarRetornoGoogle(Intent intent) {
        if (intent == null || intent.getData() == null) return;
        Uri data = intent.getData();
        if (!"spacesurvivor".equals(data.getScheme()) || !"auth".equals(data.getHost())) return;
        String idToken = data.getQueryParameter("id_token");
        String state = data.getQueryParameter("state");
        if (idToken == null || state == null) return;
        String js = "window.ssGoogleToken && window.ssGoogleToken("
                + JSONObject.quote(idToken) + "," + JSONObject.quote(state) + ")";
        webView.post(() -> webView.evaluateJavascript(js, null));
    }

    private void abrirNoNavegador(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            // Sem navegador disponível: fica no jogo, que mostra o endereço
            // da página da conta para abrir manualmente.
        }
    }

    private void esconderBarras() {
        // Tela inteira de verdade (igual ao Admin): o jogo cobre tambem a
        // area da camera e das barras do sistema, sem faixa vazia.
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        }
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            esconderBarras();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
