package com.freetime.lumastore

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.freetime.lumastore.data.AppRepository
import com.freetime.lumastore.data.DeveloperRepository
import com.freetime.lumastore.data.StoreApp
import com.freetime.lumastore.data.supabase
import com.freetime.lumastore.install.ApkInstaller
import com.freetime.lumastore.notifications.NotificationSyncJobService
import com.freetime.lumastore.notifications.SystemNotificationManager
import com.freetime.lumastore.ui.theme.LumaStoreTheme
import com.freetime.warn.FreetimeWarn
import com.freetime.warn.FreetimeWarnFrequency
import com.freetime.warn.rememberFreetimeWarnState
import io.github.jan.supabase.auth.handleDeeplinks

private enum class MainScreen {
    DISCOVER,
    SEARCH,
    MY_APPS,
    SOURCES,
    DEVELOPER,
    ACCOUNT,
}

class MainActivity : ComponentActivity() {
    private val repository by lazy { AppRepository(applicationContext) }
    private val developerRepository by lazy {
        DeveloperRepository(applicationContext)
    }
    private val installedAppsRevision = mutableIntStateOf(0)
    private val sourcesRevision = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleSupabaseDeepLinkSafely(intent)
        handleFdroidRepositoryLink(intent)
        scheduleNotificationSyncSafely()
        enableEdgeToEdge()

        setContent {
            val revision = installedAppsRevision.intValue
            val currentSourcesRevision = sourcesRevision.intValue
            val deepLinkedAppId = deepLinkedAppId(intent.data)
            var accountRequestedAppId by rememberSaveable {
                mutableStateOf<String?>(null)
            }
            var screen by rememberSaveable {
                mutableStateOf(
                    if (
                        intent.getBooleanExtra(
                            SystemNotificationManager.EXTRA_OPEN_DEVELOPER,
                            false,
                        )
                    ) {
                        MainScreen.DEVELOPER
                    } else if (deepLinkedAppId(intent.data) != null) {
                        MainScreen.SEARCH
                    } else if (isFdroidRepositoryLink(intent.data)) {
                        MainScreen.SOURCES
                    } else {
                        MainScreen.DISCOVER
                    },
                )
            }
            val navigationGuard = remember { EditorNavigationGuard() }
            fun navigate(target: MainScreen) {
                if (target != screen)
                    navigationGuard.request { screen = target }
            }
            var searchMounted by rememberSaveable {
                mutableStateOf(screen == MainScreen.SEARCH)
            }
            var myAppsMounted by rememberSaveable {
                mutableStateOf(screen == MainScreen.MY_APPS)
            }
            var sourcesMounted by rememberSaveable {
                mutableStateOf(screen == MainScreen.SOURCES)
            }
            var developerMounted by rememberSaveable {
                mutableStateOf(screen == MainScreen.DEVELOPER)
            }
            var accountMounted by rememberSaveable {
                mutableStateOf(screen == MainScreen.ACCOUNT)
            }

            LaunchedEffect(screen) {
                when (screen) {
                    MainScreen.SEARCH -> searchMounted = true
                    MainScreen.MY_APPS -> myAppsMounted = true
                    MainScreen.SOURCES -> sourcesMounted = true
                    MainScreen.DEVELOPER -> developerMounted = true
                    MainScreen.ACCOUNT -> accountMounted = true
                    MainScreen.DISCOVER -> Unit
                }
            }

            // Automatic day/night theme without weather or location data.
            // Light from 07:00 to 19:00, dark for the rest of the day.
            var currentHour by remember {
                mutableIntStateOf(java.time.LocalTime.now().hour)
            }
            LaunchedEffect(Unit) {
                while (true) {
                    currentHour = java.time.LocalTime.now().hour
                    kotlinx.coroutines.delay(60_000)
                }
            }
            val darkTheme = currentHour < 7 || currentHour >= 19
            val oledMode =
                remember(currentSourcesRevision) {
                    repository.oledModeEnabled()
                }
            val availableUpdateCount =
                remember(revision, currentSourcesRevision) {
                    repository
                        .currentApps()
                        .groupBy { it.id }
                        .count { (packageName, variants) ->
                            val installed = installedVersionCode(packageName)
                            installed != null &&
                                (repository
                                    .preferredVariant(
                                        packageName,
                                        variants,
                                        installed,
                                    )
                                    ?.versionCode ?: installed) > installed
                        }
                }

            LumaStoreTheme(darkTheme = darkTheme, oledMode = oledMode) {
                val warnState =
                    rememberFreetimeWarnState(
                        context = this@MainActivity,
                        appName = getString(R.string.app_name),
                        versionCode =
                            packageManager
                                .getPackageInfo(packageName, 0)
                                .longVersionCode,
                        frequency = FreetimeWarnFrequency.ONCE_PER_VERSION,
                    )
                CompositionLocalProvider(
                    LocalEditorNavigationGuard provides navigationGuard,
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            val wideWindow = maxWidth >= 840.dp
                            val density = LocalDensity.current
                            var bottomNavigationHeight by remember {
                                mutableStateOf(0.dp)
                            }
                            val compactNavigation = maxWidth < 430.dp
                            Box(Modifier.fillMaxSize()) {
                                Box(
                                    // Reserve the measured overlay once for
                                    // every destination, including dialogs'
                                    // owners.
                                    Modifier.fillMaxSize()
                                        .padding(
                                            start =
                                                if (wideWindow) 104.dp
                                                else 0.dp,
                                            bottom =
                                                if (wideWindow) 0.dp
                                                else bottomNavigationHeight,
                                        )
                                        .consumeWindowInsets(
                                            PaddingValues(
                                                bottom =
                                                    if (wideWindow) 0.dp
                                                    else bottomNavigationHeight,
                                            ),
                                        ),
                                ) {
                                    PersistentScreen(
                                        visible = screen == MainScreen.DISCOVER,
                                    ) {
                                        key(currentSourcesRevision) {
                                            FdroidDiscoverScreen(
                                                repository = repository,
                                                installedVersionCode = {
                                                    installedVersionCode(it)
                                                },
                                                installedVersionName = {
                                                    installedVersionName(it)
                                                },
                                                openInstalledApp = {
                                                    openInstalledApp(it)
                                                },
                                                canInstallPackages = {
                                                    canInstallUnknownApps()
                                                },
                                                requestInstallPermission = {
                                                    openInstallPermission()
                                                },
                                                install = installerCallback(),
                                            )
                                        }
                                    }

                                    if (searchMounted) {
                                        PersistentScreen(
                                            visible =
                                                screen == MainScreen.SEARCH,
                                        ) {
                                            key(currentSourcesRevision) {
                                                FdroidSearchScreen(
                                                    repository = repository,
                                                    initialAppId =
                                                        accountRequestedAppId
                                                            ?: deepLinkedAppId,
                                                    installedVersionCode = {
                                                        installedVersionCode(it)
                                                    },
                                                    installedVersionName = {
                                                        installedVersionName(it)
                                                    },
                                                    openInstalledApp = {
                                                        openInstalledApp(it)
                                                    },
                                                    canInstallPackages = {
                                                        canInstallUnknownApps()
                                                    },
                                                    requestInstallPermission = {
                                                        openInstallPermission()
                                                    },
                                                    install =
                                                        installerCallback(),
                                                )
                                            }
                                        }
                                    }

                                    if (myAppsMounted) {
                                        PersistentScreen(
                                            visible =
                                                screen == MainScreen.MY_APPS,
                                        ) {
                                            key(currentSourcesRevision) {
                                                MyAppsScreen(
                                                    repository = repository,
                                                    installedAppsRevision =
                                                        revision,
                                                    installedPackageNames = {
                                                        installedPackageNames()
                                                    },
                                                    installedVersionCode = {
                                                        installedVersionCode(it)
                                                    },
                                                    installedVersionName = {
                                                        installedVersionName(it)
                                                    },
                                                    openInstalledApp = {
                                                        openInstalledApp(it)
                                                    },
                                                    canInstallPackages = {
                                                        canInstallUnknownApps()
                                                    },
                                                    requestInstallPermission = {
                                                        openInstallPermission()
                                                    },
                                                    install =
                                                        installerCallback(),
                                                )
                                            }
                                        }
                                    }

                                    if (sourcesMounted) {
                                        PersistentScreen(
                                            visible =
                                                screen == MainScreen.SOURCES,
                                        ) {
                                            SettingsScreen(
                                                repository = repository,
                                                onBack = {
                                                    navigate(
                                                        MainScreen.DISCOVER,
                                                    )
                                                },
                                                onSourcesChanged = {
                                                    sourcesRevision.intValue++
                                                },
                                            )
                                        }
                                    }

                                    if (developerMounted) {
                                        PersistentScreen(
                                            visible =
                                                screen == MainScreen.DEVELOPER,
                                        ) {
                                            DeveloperScreen(
                                                repository =
                                                    developerRepository,
                                                onBack = {
                                                    navigate(
                                                        MainScreen.DISCOVER,
                                                    )
                                                },
                                                active =
                                                    screen ==
                                                        MainScreen.DEVELOPER,
                                            )
                                        }
                                    }

                                    if (accountMounted) {
                                        PersistentScreen(
                                            visible =
                                                screen == MainScreen.ACCOUNT,
                                        ) {
                                            AccountScreen(
                                                repository =
                                                    developerRepository,
                                                onOpenApp = { appId ->
                                                    accountRequestedAppId =
                                                        appId
                                                    searchMounted = true
                                                    navigate(MainScreen.SEARCH)
                                                },
                                            )
                                        }
                                    }
                                }

                                if (wideWindow) {
                                    Column(
                                        modifier =
                                            Modifier.align(
                                                    Alignment.CenterStart,
                                                )
                                                .width(96.dp)
                                                .padding(start = 12.dp)
                                                .padding(
                                                    horizontal = 7.dp,
                                                    vertical = 10.dp,
                                                ),
                                        horizontalAlignment =
                                            Alignment.CenterHorizontally,
                                        verticalArrangement =
                                            Arrangement.spacedBy(5.dp),
                                    ) {
                                        FdroidRailItem(
                                            screen == MainScreen.DISCOVER,
                                            { navigate(MainScreen.DISCOVER) },
                                            stringResource(R.string.discover),
                                        ) {
                                            Icon(
                                                Icons.Filled.Explore,
                                                contentDescription = null,
                                            )
                                        }
                                        FdroidRailItem(
                                            screen == MainScreen.SEARCH,
                                            { navigate(MainScreen.SEARCH) },
                                            stringResource(R.string.search),
                                        ) {
                                            Icon(
                                                Icons.Filled.Search,
                                                contentDescription = null,
                                            )
                                        }
                                        FdroidRailItem(
                                            screen == MainScreen.MY_APPS,
                                            { navigate(MainScreen.MY_APPS) },
                                            stringResource(R.string.my_apps),
                                            availableUpdateCount,
                                        ) {
                                            Icon(
                                                Icons.Filled.Apps,
                                                contentDescription = null,
                                            )
                                        }
                                        FdroidRailItem(
                                            screen == MainScreen.SOURCES,
                                            { navigate(MainScreen.SOURCES) },
                                            stringResource(R.string.sources),
                                        ) {
                                            Icon(
                                                Icons.Filled.Storage,
                                                contentDescription = null,
                                            )
                                        }
                                        FdroidRailItem(
                                            screen == MainScreen.DEVELOPER,
                                            { navigate(MainScreen.DEVELOPER) },
                                            stringResource(R.string.developer),
                                        ) {
                                            Icon(
                                                Icons.Filled.Code,
                                                contentDescription = null,
                                            )
                                        }
                                        FdroidRailItem(
                                            screen == MainScreen.ACCOUNT,
                                            { navigate(MainScreen.ACCOUNT) },
                                            stringResource(R.string.account),
                                        ) {
                                            Icon(
                                                Icons.Filled.AccountCircle,
                                                contentDescription = null,
                                            )
                                        }
                                    }
                                } else {
                                    NavigationBar(
                                        containerColor =
                                            MaterialTheme.colorScheme
                                                .surfaceContainer,
                                        tonalElevation = 0.dp,
                                        modifier =
                                            Modifier.align(
                                                    Alignment.BottomCenter,
                                                )
                                                .onSizeChanged {
                                                    bottomNavigationHeight =
                                                        with(density) {
                                                            it.height.toDp()
                                                        }
                                                },
                                    ) {
                                        MainScreen.entries.forEach { destination
                                            ->
                                            val label =
                                                stringResource(
                                                    when (destination) {
                                                        MainScreen.DISCOVER ->
                                                            R.string.discover
                                                        MainScreen.SEARCH ->
                                                            R.string.search
                                                        MainScreen.MY_APPS ->
                                                            R.string.my_apps
                                                        MainScreen.SOURCES ->
                                                            R.string.sources
                                                        MainScreen.DEVELOPER ->
                                                            R.string.developer
                                                        MainScreen.ACCOUNT ->
                                                            R.string.account
                                                    },
                                                )
                                            val image =
                                                when (destination) {
                                                    MainScreen.DISCOVER ->
                                                        Icons.Filled.Explore
                                                    MainScreen.SEARCH ->
                                                        Icons.Filled.Search
                                                    MainScreen.MY_APPS ->
                                                        Icons.Filled.Apps
                                                    MainScreen.SOURCES ->
                                                        Icons.Filled.Storage
                                                    MainScreen.DEVELOPER ->
                                                        Icons.Filled.Code
                                                    MainScreen.ACCOUNT ->
                                                        Icons.Filled
                                                            .AccountCircle
                                                }
                                            NavigationBarItem(
                                                selected =
                                                    screen == destination,
                                                onClick = {
                                                    navigate(destination)
                                                },
                                                alwaysShowLabel =
                                                    !compactNavigation,
                                                label = {
                                                    Text(
                                                        label,
                                                        maxLines = 1,
                                                        overflow =
                                                            TextOverflow
                                                                .Ellipsis,
                                                    )
                                                },
                                                icon = {
                                                    if (
                                                        destination ==
                                                            MainScreen
                                                                .MY_APPS &&
                                                            availableUpdateCount >
                                                                0
                                                    ) {
                                                        BadgedBox(
                                                            badge = {
                                                                Badge {
                                                                    Text(
                                                                        availableUpdateCount
                                                                            .toString(),
                                                                        maxLines =
                                                                            1,
                                                                    )
                                                                }
                                                            },
                                                        ) {
                                                            Icon(
                                                                image,
                                                                contentDescription =
                                                                    label,
                                                            )
                                                        }
                                                    } else
                                                        Icon(
                                                            image,
                                                            contentDescription =
                                                                label,
                                                        )
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        FreetimeWarn(state = warnState)
                    }
                }
            }
        }
    }

    @Composable
    private fun RowScope.FdroidNavigationItem(
        selected: Boolean,
        onClick: () -> Unit,
        label: String,
        badgeCount: Int = 0,
        compact: Boolean = false,
        icon: @Composable () -> Unit,
    ) {
        val emphasis by
            animateFloatAsState(
                if (selected) 1f else 0.82f,
                label = "navEmphasis",
            )
        Box(
            modifier =
                Modifier.weight(1f)
                    .padding(horizontal = 1.dp)
                    .animateContentSize()
                    .clickable(onClick = onClick)
                    .padding(
                        horizontal = if (compact) 1.dp else 3.dp,
                        vertical = 7.dp,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.alpha(emphasis),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (badgeCount > 0) {
                    BadgedBox(
                        badge = {
                            Badge { Text(badgeCount.toString(), maxLines = 1) }
                        },
                    ) {
                        icon()
                    }
                } else icon()
                AnimatedVisibility(
                    visible = !compact || selected,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color =
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface,
                        fontWeight =
                            if (selected) FontWeight.SemiBold
                            else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    @Composable
    private fun FdroidRailItem(
        selected: Boolean,
        onClick: () -> Unit,
        label: String,
        badgeCount: Int = 0,
        icon: @Composable () -> Unit,
    ) {
        NavigationRailItem(
            selected = selected,
            onClick = onClick,
            icon = {
                if (badgeCount > 0) {
                    BadgedBox(
                        badge = {
                            Badge { Text(badgeCount.toString(), maxLines = 1) }
                        },
                    ) {
                        icon()
                    }
                } else icon()
            },
            label = {
                Text(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            alwaysShowLabel = true,
        )
    }

    @Composable
    private fun PersistentScreen(
        visible: Boolean,
        content: @Composable () -> Unit,
    ) {
        Surface(
            modifier =
                Modifier.fillMaxSize()
                    .zIndex(if (visible) 1f else 0f)
                    .graphicsLayer { alpha = if (visible) 1f else 0f },
            color = Color.Transparent,
        ) {
            content()
        }
    }

    private fun installerCallback():
        (
            StoreApp,
            (Int) -> Unit,
            () -> Unit,
            (Throwable) -> Unit,
        ) -> ApkInstaller.DownloadHandle =
        { app, onProgress, onReady, onError ->
            ApkInstaller.downloadAndInstall(
                this@MainActivity,
                app.id,
                app.apkUrl,
                app.expectedSha256,
                { runOnUiThread { onProgress(it) } },
                { runOnUiThread(onReady) },
                { error -> runOnUiThread { onError(error) } },
                onDownloadVerified = {
                    com.freetime.lumastore.data.LumaDownloadTracking.record(app)
                },
            )
        }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSupabaseDeepLinkSafely(intent)
        if (handleFdroidRepositoryLink(intent)) {
            recreate()
        }
    }

    private fun deepLinkedAppId(uri: Uri?): String? {
        uri ?: return null
        if (
            uri.scheme.equals("lumastore", true) && uri.host.equals("app", true)
        ) {
            return uri.pathSegments.firstOrNull()?.takeIf { it.isNotBlank() }
                ?: uri.getQueryParameter("id")?.takeIf { it.isNotBlank() }
        }
        if (
            (uri.scheme.equals("https", true) ||
                uri.scheme.equals("http", true)) &&
                uri.host.equals("luma.free-time.me", true)
        ) {
            return uri.pathSegments.firstOrNull()?.takeIf { it.isNotBlank() }
        }
        return null
    }

    private fun isFdroidRepositoryLink(uri: Uri?): Boolean =
        uri?.scheme.equals("fdroidrepo", ignoreCase = true) ||
            uri?.scheme.equals("fdroidrepos", ignoreCase = true)

    private fun handleFdroidRepositoryLink(intent: Intent): Boolean {
        val uri = intent.data ?: return false
        if (!isFdroidRepositoryLink(uri)) return false
        repository.importRepository(uri.toString()).onSuccess {
            repository.setSourceEnabled(it, true)
            sourcesRevision.intValue++
        }
        return true
    }

    override fun onResume() {
        super.onResume()
        installedAppsRevision.intValue++
    }

    private fun handleSupabaseDeepLinkSafely(intent: Intent) {
        if (intent.data == null) return
        runCatching { supabase.handleDeeplinks(intent) }
    }

    private fun scheduleNotificationSyncSafely() {
        runCatching {
            val scheduler = getSystemService(JobScheduler::class.java)
            val component =
                ComponentName(this, NotificationSyncJobService::class.java)
            scheduler.schedule(
                JobInfo.Builder(NOTIFICATION_SYNC_JOB_ID, component)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(15 * 60 * 1000L)
                    .build(),
            )
        }
    }

    private fun installedPackageNames(): Set<String> =
        packageManager.getInstalledPackages(0).mapTo(mutableSetOf()) {
            it.packageName
        }

    private fun installedVersionCode(packageName: String): Long? = runCatching {
        val info = packageManager.getPackageInfo(packageName, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION") info.versionCode.toLong()
        }
    }
        .getOrNull()

    private fun installedVersionName(packageName: String): String? =
        runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName
        }
        .getOrNull()

    private fun openInstalledApp(packageName: String): Boolean {
        val launchIntent =
            packageManager.getLaunchIntentForPackage(packageName)
                ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launchIntent)
        return true
    }

    private fun canInstallUnknownApps(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            packageManager.canRequestPackageInstalls()

    private fun openInstallPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:$packageName"),
                ),
            )
        }
    }

    companion object {
        private const val NOTIFICATION_SYNC_JOB_ID = 4201
    }
}
