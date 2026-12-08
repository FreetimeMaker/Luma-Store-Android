package com.freetime.lumastore

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import com.freetime.lumastore.data.AppRepository
import com.freetime.lumastore.data.StoreApp
import com.freetime.lumastore.install.ApkInstaller

@Composable
fun MyAppsScreen(
    repository: AppRepository,
    installedAppsRevision: Int,
    installedPackageNames: () -> Set<String>,
    installedVersionCode: (String) -> Long?,
    installedVersionName: (String) -> String?,
    openInstalledApp: (String) -> Boolean,
    canInstallPackages: () -> Boolean,
    requestInstallPermission: () -> Unit,
    install:
        (
            StoreApp,
            (Int) -> Unit,
            () -> Unit,
            (Throwable) -> Unit,
        ) -> ApkInstaller.DownloadHandle,
) {
    val allVariants =
        remember(repository, installedAppsRevision) {
            repository.loadCachedApps().groupBy { it.id }
        }
    val installed =
        remember(allVariants, installedAppsRevision) {
            allVariants
                .mapNotNull { (packageName, variants) ->
                    val code =
                        installedVersionCode(packageName)
                            ?: return@mapNotNull null
                    val app =
                        repository.preferredVariant(packageName, variants, code)
                            ?: return@mapNotNull null
                    InstalledStoreApp(
                        app,
                        code,
                        installedVersionName(packageName),
                    )
                }
                .sortedBy { it.app.name.lowercase() }
        }
    val updates =
        remember(installed) {
            installed.filter {
                it.app.versionCode > it.installedCode &&
                    !repository.isUpdateIgnored(it.app)
            }
        }
    val ignoredUpdates =
        remember(installed) {
            installed.filter {
                it.app.versionCode > it.installedCode &&
                    repository.isUpdateIgnored(it.app)
            }
        }
    val installedWithoutUpdates =
        remember(installed, updates) {
            val updateIds = updates.mapTo(mutableSetOf()) { it.app.id }
            installed.filter { it.app.id !in updateIds }
        }

    var selectedAppId by remember { mutableStateOf<String?>(null) }
    var selectedSource by
        remember(selectedAppId) { mutableStateOf<String?>(null) }
    var installingId by remember { mutableStateOf<String?>(null) }
    var installProgress by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var updateQueue by remember {
        mutableStateOf<List<InstalledStoreApp>>(emptyList())
    }
    var queueIndex by remember { mutableIntStateOf(0) }
    var queueRunning by remember { mutableStateOf(false) }
    var activeDownload by remember {
        mutableStateOf<ApkInstaller.DownloadHandle?>(null)
    }
    var lastFailedItem by remember { mutableStateOf<InstalledStoreApp?>(null) }
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current

    fun runAction(item: InstalledStoreApp) {
        if (item.app.versionCode <= item.installedCode) {
            if (!openInstalledApp(item.app.id)) error = item.app.name
            return
        }
        if (!canInstallPackages()) {
            requestInstallPermission()
            return
        }
        repository.rememberPreferredSource(item.app)
        installingId = item.app.id
        installProgress = 0
        install(
            item.app,
            { installProgress = it },
            {
                installProgress = 100
                installingId = null
            },
            {
                installingId = null
                lastFailedItem = item
                error = it.message
            },
        )
    }

    fun startUpdateQueue() {
        if (updates.isEmpty() || queueRunning) return
        if (!canInstallPackages()) {
            requestInstallPermission()
            return
        }
        updateQueue = updates
        queueIndex = 0
        queueRunning = true
    }

    LaunchedEffect(queueRunning, queueIndex, updateQueue) {
        if (!queueRunning) return@LaunchedEffect
        val item = updateQueue.getOrNull(queueIndex)
        if (item == null) {
            queueRunning = false
            installingId = null
            return@LaunchedEffect
        }
        repository.rememberPreferredSource(item.app)
        installingId = item.app.id
        installProgress = 0
        install(
            item.app,
            { installProgress = it },
            {
                installProgress = 100
                installingId = null
                queueIndex += 1
            },
            {
                installingId = null
                lastFailedItem = item
                error = it.message
                queueRunning = false
            },
        )
    }

    androidx.compose.material3.Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.my_apps)) })
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            if (updates.isNotEmpty()) {
                item {
                    Column(
                        Modifier.fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text(
                            stringResource(
                                R.string.updates_count,
                                updates.size,
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            stringResource(
                                R.string.updates_available_description,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        TextButton(
                            onClick = { startUpdateQueue() },
                            enabled = !queueRunning,
                        ) {
                            Text(stringResource(R.string.update_all))
                        }
                        Text(
                            stringResource(R.string.update_all_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (queueRunning) {
                            Text(
                                stringResource(
                                    R.string.update_queue_progress,
                                    queueIndex + 1,
                                    updateQueue.size,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        if (installingId != null) {
                            TextButton(
                                onClick = {
                                    queueRunning = false
                                    activeDownload?.cancel()
                                    activeDownload = null
                                },
                            ) {
                                Text(stringResource(R.string.cancel_download))
                            }
                        }
                        lastFailedItem?.let { failed ->
                            TextButton(
                                onClick = {
                                    error = null
                                    lastFailedItem = null
                                    runAction(failed)
                                },
                            ) {
                                Text(stringResource(R.string.retry_download))
                            }
                        }
                        error?.let {
                            Spacer(Modifier.height(8.dp))
                            Text(it, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                items(updates, key = { "update:${it.app.id}" }) { item ->
                    MyAppRow(
                        item = item,
                        installing = installingId == item.app.id,
                        progress = installProgress,
                        actionLabel = stringResource(R.string.update),
                        onClick = { selectedAppId = item.app.id },
                        onAction = { runAction(item) },
                        changelog = item.app.versionChangelog,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 92.dp),
                    )
                }
                if (ignoredUpdates.isNotEmpty()) {
                    item {
                        Text(
                            stringResource(
                                R.string.ignored_updates_count,
                                ignoredUpdates.size,
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier =
                                Modifier.padding(
                                    horizontal = 16.dp,
                                    vertical = 12.dp,
                                ),
                        )
                    }
                    items(ignoredUpdates, key = { "ignored:" + it.app.id }) {
                        item ->
                        MyAppRow(
                            item = item,
                            installing = false,
                            progress = 0,
                            actionLabel =
                                stringResource(R.string.restore_update),
                            onClick = { selectedAppId = item.app.id },
                            onAction = {
                                repository.clearIgnoredVersion(item.app.id)
                            },
                            changelog = item.app.versionChangelog,
                        )
                    }
                }
                item {
                    Text(
                        stringResource(R.string.installed_apps),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier =
                            Modifier.padding(
                                horizontal = 16.dp,
                                vertical = 16.dp,
                            ),
                    )
                }
            }

            if (updates.isEmpty() && error != null) {
                item {
                    Text(
                        error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        modifier =
                            Modifier.padding(
                                horizontal = 16.dp,
                                vertical = 8.dp,
                            ),
                    )
                }
            }

            if (installed.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.no_installed_apps),
                        modifier = Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                if (updates.isEmpty() && installedWithoutUpdates.isNotEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.installed_apps),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier =
                                Modifier.padding(
                                    horizontal = 16.dp,
                                    vertical = 16.dp,
                                ),
                        )
                    }
                }
                items(
                    installedWithoutUpdates,
                    key = { "installed:${it.app.id}" },
                ) { item ->
                    MyAppRow(
                        item = item,
                        installing = installingId == item.app.id,
                        progress = installProgress,
                        actionLabel = stringResource(R.string.open),
                        onClick = { selectedAppId = item.app.id },
                        onAction = { runAction(item) },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 92.dp),
                    )
                }
            }
        }
    }

    val variants =
        selectedAppId
            ?.let { allVariants[it] }
            .orEmpty()
            .sortedBy { it.sourceName }
    val selectedInstalledCode = selectedAppId?.let(installedVersionCode)
    val selectedApp =
        variants.firstOrNull { it.sourceName == selectedSource }
            ?: selectedAppId?.let {
                repository.preferredVariant(it, variants, selectedInstalledCode)
            }

    if (selectedApp != null) {
        val installedCode = installedVersionCode(selectedApp.id)
        val actionLabel =
            when {
                installedCode == null -> stringResource(R.string.install)
                selectedApp.versionCode > installedCode ->
                    stringResource(R.string.update)
                else -> stringResource(R.string.open)
            }
        val installing = installingId == selectedApp.id

        AppDetailsScreen(
            app = selectedApp,
            variants = variants,
            installedVersionName = installedVersionName(selectedApp.id),
            actionLabel = actionLabel,
            installing = installing,
            progress = installProgress,
            onBack = { selectedAppId = null },
            onAction = {
                if (
                    installedCode != null &&
                        selectedApp.versionCode <= installedCode
                ) {
                    openInstalledApp(selectedApp.id)
                } else if (!canInstallPackages()) {
                    requestInstallPermission()
                } else {
                    repository.rememberPreferredSource(selectedApp)
                    installingId = selectedApp.id
                    installProgress = 0
                    install(
                        selectedApp,
                        { installProgress = it },
                        {
                            installProgress = 100
                            installingId = null
                        },
                        {
                            installingId = null
                            error = it.message
                        },
                    )
                }
            },
            onSourceSelected = {
                selectedSource = it.sourceName
                repository.rememberPreferredSource(it)
            },
            onScreenshotSelected = {},
            dataSaver = repository.dataSaverEnabled(),
            onOpenUri = { uri -> runCatching { uriHandler.openUri(uri) } },
            onShare = { shared ->
                val shareIntent =
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, shared.name)
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "https://luma.free-time.me/" +
                                android.net.Uri.encode(shared.id),
                        )
                    }
                context.startActivity(
                    Intent.createChooser(
                        shareIntent,
                        context.getString(R.string.share),
                    ),
                )
            },
            isUpdateIgnored = repository.isUpdateIgnored(selectedApp),
            onIgnoreUpdateToggle = {
                if (repository.isUpdateIgnored(selectedApp))
                    repository.clearIgnoredVersion(selectedApp.id)
                else repository.ignoreVersion(selectedApp)
            },
            signatureConflict = repository.signatureConflict(variants),
            verifiedMetadata = repository.verifiedMetadata(selectedApp),
            similarApps = repository.similarApps(selectedApp),
            onSimilarAppSelected = { selectedAppId = it.id },
        )
    }
}

@Composable
private fun MyAppRow(
    item: InstalledStoreApp,
    installing: Boolean,
    progress: Int,
    actionLabel: String,
    onClick: () -> Unit,
    onAction: () -> Unit,
    changelog: String? = null,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = Color.Transparent,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FallbackAppIcon(item.app, 60)
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        item.app.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(
                            R.string.installed_and_available_version,
                            item.installedName ?: item.installedCode.toString(),
                            item.app.version,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(
                    onClick = onAction,
                    enabled = !installing,
                ) {
                    Text(
                        if (installing)
                            stringResource(R.string.install_progress, progress)
                        else actionLabel,
                    )
                }
            }
            changelog
                ?.takeIf { it.isNotBlank() }
                ?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.whats_new),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            if (installing) {
                Spacer(Modifier.height(6.dp))
                if (progress > 0) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

private data class InstalledStoreApp(
    val app: StoreApp,
    val installedCode: Long,
    val installedName: String?,
)

@Composable
private fun FallbackAppIcon(app: StoreApp, size: Int, index: Int = 0) {
    val candidates = app.iconUrls.ifEmpty { listOfNotNull(app.iconUrl) }
    if (index >= candidates.size) {
        Box(
            modifier =
                Modifier.size(size.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(app.name.take(1).uppercase(), fontWeight = FontWeight.Bold)
        }
        return
    }
    SubcomposeAsyncImage(
        model = candidates[index],
        contentDescription = stringResource(R.string.icon_of, app.name),
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(size.dp).clip(MaterialTheme.shapes.large),
        loading = { SubcomposeAsyncImageContent() },
        success = { SubcomposeAsyncImageContent() },
        error = { FallbackAppIcon(app, size, index + 1) },
    )
}
