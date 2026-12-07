package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.text.method.LinkMovementMethod
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.TextView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.text.HtmlCompat
import com.example.R
import com.example.data.model.CourseModuleDto
import com.example.data.model.UserSession
import com.example.data.repository.MoodleRepository
import com.example.data.repository.MoodleUrlUtils
import com.example.ui.components.ErrorStateCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
fun FormattedHtmlContent(
    html: String,
    modifier: Modifier = Modifier,
    textSizeSp: Float = 15.5f
) {
    val textColorArgb = MaterialTheme.colorScheme.onSurface.toArgb()
    val linkColorArgb = MaterialTheme.colorScheme.primary.toArgb()

    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { ctx ->
            TextView(ctx).apply {
                movementMethod = LinkMovementMethod.getInstance()
                setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
                setLineSpacing(0f, 1.35f)
            }
        },
        update = { textView ->
            textView.setTextColor(textColorArgb)
            textView.setLinkTextColor(linkColorArgb)
            textView.text = HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT)
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageViewerScreen(
    title: String,
    courseId: Int,
    module: CourseModuleDto,
    session: UserSession,
    repository: MoodleRepository,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var htmlContent by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(courseId, module.id, reloadKey) {
        errorMessage = null
        htmlContent = null
        repository.getPageHtmlContent(session, courseId, module).fold(
            onSuccess = { htmlContent = it },
            onFailure = { errorMessage = it.message ?: "Unable to load page content." }
        )
    }

    val textColorArgb = MaterialTheme.colorScheme.onSurface.toArgb()
    val linkColorArgb = MaterialTheme.colorScheme.primary.toArgb()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("page_viewer_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                errorMessage != null -> {
                    ErrorStateCard(
                        message = errorMessage.orEmpty(),
                        onRetry = { reloadKey++ },
                        modifier = Modifier
                            .padding(16.dp)
                            .widthIn(max = 760.dp)
                    )
                }

                htmlContent == null -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            modifier = Modifier
                                .widthIn(max = 760.dp)
                                .fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            FormattedHtmlContent(
                                html = htmlContent.orEmpty(),
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    title: String,
    fileUrl: String,
    fileName: String,
    session: UserSession,
    repository: MoodleRepository,
    onOpenExternally: (String) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    val authedUrl = remember(fileUrl, session.token) {
        MoodleUrlUtils.appendTokenToUrl(fileUrl, session.token) ?: fileUrl
    }

    LaunchedEffect(fileUrl, reloadKey) {
        isLoading = true
        errorMessage = null
        repository.downloadFileToCache(session, fileUrl, fileName).fold(
            onSuccess = { downloadedFile ->
                val rendered = withContext(Dispatchers.IO) {
                    runCatching {
                        val bitmaps = mutableListOf<Bitmap>()
                        ParcelFileDescriptor.open(
                            downloadedFile,
                            ParcelFileDescriptor.MODE_READ_ONLY
                        ).use { pfd ->
                            PdfRenderer(pfd).use { renderer ->
                                val count = renderer.pageCount.coerceAtMost(40)
                                for (index in 0 until count) {
                                    renderer.openPage(index).use { page ->
                                        val width = (page.width * 2).coerceIn(800, 1800)
                                        val height = (width * page.height.toFloat() / page.width.toFloat()).toInt()
                                        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                        bmp.eraseColor(android.graphics.Color.WHITE)
                                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                        bitmaps.add(bmp)
                                    }
                                }
                            }
                        }
                        bitmaps.toList()
                    }
                }
                rendered.fold(
                    onSuccess = {
                        pages = it
                        isLoading = false
                    },
                    onFailure = {
                        errorMessage = "Could not preview PDF in-app. Tap Open Externally to view or download."
                        isLoading = false
                    }
                )
            },
            onFailure = { err ->
                errorMessage = err.message ?: "Failed to download PDF."
                isLoading = false
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { onOpenExternally(authedUrl) }) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = stringResource(R.string.download_file)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                isLoading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Loading document…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                errorMessage != null -> {
                    Column(
                        modifier = Modifier
                            .padding(16.dp)
                            .widthIn(max = 760.dp)
                            .align(Alignment.TopCenter)
                    ) {
                        ErrorStateCard(
                            message = errorMessage.orEmpty(),
                            onRetry = { reloadKey++ }
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        itemsIndexed(pages) { index, bitmap ->
                            Surface(
                                modifier = Modifier
                                    .widthIn(max = 820.dp)
                                    .fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                shadowElevation = 2.dp
                            ) {
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "Page ${index + 1}",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebViewerScreen(
    title: String,
    url: String,
    allowJsLoginFallback: Boolean = false,
    fallbackUsername: String = "",
    fallbackPassword: String = "",
    fallbackNotice: String? = null,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var progress by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var fileUploadCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var webViewInstanceKey by remember { mutableIntStateOf(0) }
    var useSoftwareLayer by remember { mutableStateOf(false) }
    var rendererCrashCount by remember { mutableIntStateOf(0) }
    var showRendererFallback by remember { mutableStateOf(false) }
    var hasAttemptedJsLogin by remember { mutableStateOf(false) }
    var loginWarningMessage by remember { mutableStateOf<String?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        fileUploadCallback?.onReceiveValue(uris.toTypedArray())
        fileUploadCallback = null
    }

    BackHandler(enabled = canGoBack && !showRendererFallback) {
        webViewRef?.goBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            fileUploadCallback?.onReceiveValue(null)
            fileUploadCallback = null
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (!showRendererFallback && webViewRef?.canGoBack() == true) {
                                webViewRef?.goBack()
                            } else {
                                onBackClick()
                            }
                        },
                        modifier = Modifier.testTag("web_viewer_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val currentUrl = webViewRef?.url ?: url
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl))
                                )
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.open_in_browser)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!showRendererFallback && loginWarningMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = loginWarningMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }

            if (!showRendererFallback && progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer
                )
            }

            if (showRendererFallback) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Page Renderer Interrupted",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "The embedded browser renderer stopped unexpectedly. You can reload the page or open it in your device browser.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(stringResource(R.string.open_in_browser))
                                }
                                Button(
                                    onClick = {
                                        showRendererFallback = false
                                        useSoftwareLayer = true
                                        webViewInstanceKey++
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(stringResource(R.string.retry))
                                }
                            }
                        }
                    }
                }
            } else {
                key(webViewInstanceKey) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                if (useSoftwareLayer) {
                                    setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    setRendererPriorityPolicy(
                                        WebView.RENDERER_PRIORITY_IMPORTANT,
                                        false
                                    )
                                    settings.safeBrowsingEnabled = false
                                }
                                runCatching {
                                    CookieManager.getInstance().setAcceptCookie(true)
                                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                }
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val targetUri = request?.url ?: return false
                                        val scheme = targetUri.scheme.orEmpty().lowercase()
                                        if (scheme != "http" && scheme != "https") {
                                            runCatching {
                                                ctx.startActivity(Intent(Intent.ACTION_VIEW, targetUri))
                                            }
                                            return true
                                        }
                                        return false
                                    }

                                    override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                                        canGoBack = view?.canGoBack() == true
                                        val isLoginPage = loadedUrl?.contains("/login/index.php", ignoreCase = true) == true
                                        if (isLoginPage && allowJsLoginFallback) {
                                            if (!hasAttemptedJsLogin &&
                                                fallbackUsername.isNotBlank() &&
                                                fallbackPassword.isNotBlank()
                                            ) {
                                                hasAttemptedJsLogin = true
                                                val quotedUser = JSONObject.quote(fallbackUsername)
                                                val quotedPass = JSONObject.quote(fallbackPassword)
                                                val js = """
                                                    (function() {
                                                      var u = document.querySelector('input[name="username"], #username');
                                                      var p = document.querySelector('input[name="password"], #password');
                                                      if (!u || !p) return 'NO_FORM';
                                                      u.value = $quotedUser;
                                                      u.dispatchEvent(new Event('input', { bubbles: true }));
                                                      p.value = $quotedPass;
                                                      p.dispatchEvent(new Event('input', { bubbles: true }));
                                                      var btn = document.querySelector('#loginbtn, button[type="submit"], input[type="submit"]');
                                                      if (btn) { btn.click(); return 'CLICKED'; }
                                                      if (u.form) { u.form.submit(); return 'SUBMITTED'; }
                                                      return 'NO_SUBMIT';
                                                    })();
                                                """.trimIndent()
                                                view?.evaluateJavascript(js) { result ->
                                                    if (result?.contains("NO_FORM") == true || result?.contains("NO_SUBMIT") == true) {
                                                        loginWarningMessage = fallbackNotice
                                                            ?: "Automatic web login is unavailable for this page. Please sign in below."
                                                    }
                                                }
                                            } else {
                                                loginWarningMessage = fallbackNotice
                                                    ?: "Automatic web login could not complete. Please sign in below or open externally."
                                            }
                                        } else if (!isLoginPage) {
                                            loginWarningMessage = null
                                        }
                                    }

                                    override fun onRenderProcessGone(
                                        view: WebView?,
                                        detail: RenderProcessGoneDetail?
                                    ): Boolean {
                                        val targetUrl = view?.url ?: url
                                        (view?.parent as? ViewGroup)?.removeView(view)
                                        runCatching { view?.destroy() }
                                        if (webViewRef === view) {
                                            webViewRef = null
                                        }
                                        rendererCrashCount++
                                        if (rendererCrashCount <= 1) {
                                            useSoftwareLayer = true
                                            webViewInstanceKey++
                                        } else {
                                            showRendererFallback = true
                                        }
                                        if (targetUrl.isNotBlank() && showRendererFallback) {
                                            canGoBack = false
                                        }
                                        return true
                                    }
                                }

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        progress = newProgress
                                    }

                                    override fun onShowFileChooser(
                                        webView: WebView?,
                                        filePathCallback: ValueCallback<Array<Uri>>?,
                                        fileChooserParams: FileChooserParams?
                                    ): Boolean {
                                        fileUploadCallback?.onReceiveValue(null)
                                        fileUploadCallback = filePathCallback
                                        filePickerLauncher.launch("*/*")
                                        return true
                                    }
                                }

                                loadUrl(url)
                                webViewRef = this
                            }
                        },
                        onRelease = { view ->
                            if (webViewRef === view) {
                                webViewRef = null
                            }
                            runCatching {
                                view.stopLoading()
                                view.onPause()
                                view.webChromeClient = null
                                view.webViewClient = WebViewClient()
                                view.removeAllViews()
                                view.destroy()
                            }
                        }
                    )
                }
            }
        }
    }
}
