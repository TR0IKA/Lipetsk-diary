package ru.troika.diary

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONTokener

private const val SITE = "https://edu.schools48.ru/"
private const val ESIA = "https://edu.schools48.ru/journal-esia-region-action"

private fun isDiaryPage(url: String?): Boolean {
    val uri = Uri.parse(url ?: return false)
    val host = uri.host ?: return false
    return uri.scheme == "https" && (host == "schools48.ru" || host.endsWith(".schools48.ru"))
}

// Копия страницы без скриптов, полей ввода и адресов: в них могут быть ключи сессии
private const val PAGE_COPY = """
(function () {
    var root = document.documentElement.cloneNode(true);
    root.querySelectorAll('script,style,noscript,iframe,input,textarea,meta,link,svg').forEach(function (e) { e.remove(); });
    root.querySelectorAll('*').forEach(function (e) {
        ['href', 'src', 'srcset', 'action', 'value', 'style', 'onclick'].forEach(function (a) { e.removeAttribute(a); });
    });
    return root.outerHTML;
})()
"""

/**
 * Настоящий дневник с сайта. Вход идёт на официальной странице Госуслуг: приложение не читает и не хранит
 * пароль, остаются только cookie сессии внутри WebView.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebDiary(onClose: () -> Unit) {
    val context = LocalContext.current
    var loading by remember { mutableStateOf(true) }
    var url by remember { mutableStateOf(ESIA) }
    var page by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    val web = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.url.scheme != "https"

                override fun onPageStarted(view: WebView, address: String, favicon: Bitmap?) {
                    loading = true
                    url = address
                }

                override fun onPageFinished(view: WebView, address: String) {
                    loading = false
                    url = address
                    CookieManager.getInstance().flush()
                }
            }
            loadUrl(ESIA)
        }
    }
    DisposableEffect(Unit) { onDispose { web.destroy() } }
    BackHandler { if (web.canGoBack()) web.goBack() else onClose() }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        if (uri != null) message = runCatching {
            context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(page.toByteArray()) }
            "Страница сохранена. В ней могут быть имя и оценки"
        }.getOrDefault("Не получилось сохранить")
        page = ""
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            TextButton(onClick = onClose) { Text("← Закрыть") }
            TextButton(onClick = { web.loadUrl(SITE) }) { Text("Дневник") }
            TextButton(onClick = { web.loadUrl(ESIA) }) { Text("Госуслуги") }
            TextButton(onClick = { web.reload() }) { Text("Обновить") }
            TextButton(
                enabled = isDiaryPage(url) && !loading,
                onClick = {
                    web.evaluateJavascript(PAGE_COPY) { result ->
                        page = runCatching { JSONTokener(result).nextValue() as String }.getOrDefault("")
                        if (page.isNotEmpty()) save.launch("diary-page.html")
                    }
                },
            ) { Text("Сохранить страницу") }
            TextButton(onClick = {
                CookieManager.getInstance().removeAllCookies { web.loadUrl(SITE) }
                WebStorage.getInstance().deleteAllData()
                web.clearCache(true)
                web.clearHistory()
                message = "Вы вышли из аккаунта"
            }) { Text("Выйти") }
        }
        Text(Uri.parse(url).host.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.tertiary)
        AndroidView(factory = { web }, modifier = Modifier.weight(1f).fillMaxWidth())
    }
}
