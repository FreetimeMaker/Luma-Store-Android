package com.freetime.lumastore

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Typography
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import com.freetime.lumastore.data.LumaStoreApi
import com.freetime.lumastore.data.PublicAppReview
import com.freetime.lumastore.data.StoreApp
import com.freetime.lumastore.data.supabase
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDetailsScreen(
    app: StoreApp,
    variants: List<StoreApp>,
    installedVersionName: String?,
    actionLabel: String,
    installing: Boolean,
    progress: Int,
    onBack: () -> Unit,
    onAction: () -> Unit,
    onSourceSelected: (StoreApp) -> Unit,
    onScreenshotSelected: (String) -> Unit,
    dataSaver: Boolean = false,
    onOpenUri: (String) -> Unit,
    onShare: (StoreApp) -> Unit = {},
    onDeveloperSelected: (String) -> Unit = {},
    isUpdateIgnored: Boolean = false,
    onIgnoreUpdateToggle: () -> Unit = {},
    signatureConflict: Boolean = false,
    verifiedMetadata: Boolean = false,
    similarApps: List<StoreApp> = emptyList(),
    onSimilarAppSelected: (StoreApp) -> Unit = {},
) {
    // Keep the classic detail layout independent of the app-wide expressive
    // theme.
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = Shapes(),
        typography = Typography(),
    ) {
        val topAppBarState = rememberTopAppBarState()
        val scrollBehavior =
            TopAppBarDefaults.enterAlwaysScrollBehavior(topAppBarState)
        val scrollState = rememberScrollState()
        val sectionShape = MaterialTheme.shapes.medium
        val actionShape = MaterialTheme.shapes.extraLarge
        var favorite by remember(app.id) { mutableStateOf(false) }
        var favoriteSignedIn by remember(app.id) { mutableStateOf(false) }
        var favoriteWorking by remember(app.id) { mutableStateOf(false) }
        var favoriteError by remember(app.id) { mutableStateOf<String?>(null) }
        val favoriteScope = rememberCoroutineScope()
        var headerRating by
            remember(app.id) {
                mutableStateOf<com.freetime.lumastore.data.AppRatingSummary?>(
                    null,
                )
            }
        var developerProfile by
            remember(app.developerId) {
                mutableStateOf<
                    com.freetime.lumastore.data.PublicDeveloperProfile?,
                >(
                    null,
                )
            }
        val developerFunding = developerProfile?.funding

        LaunchedEffect(app.id) {
            headerRating =
                runCatching { LumaStoreApi.ratings(app.id) }.getOrNull()
        }
        LaunchedEffect(app.developerId) {
            developerProfile =
                app.developerId?.let {
                    runCatching { LumaStoreApi.developerProfile(it) }
                        .getOrNull()
                }
        }

        LaunchedEffect(app.id) {
            supabase.auth.awaitInitialization()
            supabase.auth.sessionStatus.collect {
                favoriteSignedIn = supabase.auth.currentSessionOrNull() != null
                favorite =
                    if (favoriteSignedIn)
                        runCatching { LumaStoreApi.isFavorite(app.id) }
                            .getOrDefault(false)
                    else false
            }
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wideDetails = maxWidth >= 840.dp
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground,
                modifier =
                    Modifier.fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                app.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        navigationIcon = {
                            TextButton(onClick = onBack) {
                                Text(
                                    stringResource(
                                        R.string.symbol_back_chevron,
                                    ),
                                    style =
                                        MaterialTheme.typography.headlineSmall,
                                )
                            }
                        },
                        actions = {
                            TextButton(
                                onClick = {
                                    if (favoriteSignedIn && !favoriteWorking) {
                                        val previous = favorite
                                        favorite = !previous
                                        favoriteWorking = true
                                        favoriteError = null
                                        favoriteScope.launch {
                                            runCatching {
                                                if (previous)
                                                    LumaStoreApi.removeFavorite(
                                                        app.id,
                                                    )
                                                else
                                                    LumaStoreApi.addFavorite(
                                                        app.id,
                                                    )
                                            }
                                                .onFailure {
                                                    favorite = previous
                                                    favoriteError = it.message
                                                }
                                            favoriteWorking = false
                                        }
                                    }
                                },
                                enabled = favoriteSignedIn && !favoriteWorking,
                            ) {
                                Icon(
                                    imageVector =
                                        if (favorite) Icons.Filled.Favorite
                                        else Icons.Outlined.FavoriteBorder,
                                    contentDescription =
                                        stringResource(
                                            if (favorite)
                                                R.string.remove_favorite
                                            else R.string.add_favorite,
                                        ),
                                    tint =
                                        if (favorite)
                                            MaterialTheme.colorScheme.primary
                                        else
                                            MaterialTheme.colorScheme
                                                .onSurfaceVariant,
                                )
                            }
                        },
                        scrollBehavior = scrollBehavior,
                        colors = TopAppBarDefaults.topAppBarColors(),
                    )
                },
            ) { innerPadding ->
                Column(
                    modifier =
                        Modifier.fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(
                                start = 0.dp,
                                end = 0.dp,
                                top = innerPadding.calculateTopPadding(),
                                bottom = innerPadding.calculateBottomPadding(),
                            ),
                ) {
                    favoriteError?.let {
                        Text(
                            text = it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier =
                                Modifier.fillMaxWidth()
                                    .padding(
                                        horizontal = 16.dp,
                                        vertical = 4.dp,
                                    ),
                        )
                    }

                    AppDetailsHeader(
                        app = app,
                        variants = variants,
                        installedVersionName = installedVersionName,
                        actionLabel = actionLabel,
                        showAction =
                            !(app.id == "com.freetime.lumastore" &&
                                installedVersionName != null &&
                                actionLabel == stringResource(R.string.open)),
                        installing = installing,
                        progress = progress,
                        onAction = onAction,
                        onSourceSelected = onSourceSelected,
                        onDeveloperSelected = onDeveloperSelected,
                        rating = headerRating,
                        actionShape = actionShape,
                    )

                    if (signatureConflict) {
                        ElevatedCard(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .padding(
                                        horizontal = 16.dp,
                                        vertical = 8.dp,
                                    ),
                            shape = sectionShape,
                            colors = CardDefaults.elevatedCardColors(),
                            elevation =
                                CardDefaults.elevatedCardElevation(
                                    defaultElevation = 0.dp,
                                ),
                        ) {
                            Text(
                                stringResource(R.string.signature_conflict),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error,
                                modifier =
                                    Modifier.padding(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 14.dp,
                                        bottom = 4.dp,
                                    ),
                            )
                            Text(
                                stringResource(
                                    R.string.signature_conflict_description,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier =
                                    Modifier.padding(
                                        start = 16.dp,
                                        end = 16.dp,
                                        bottom = 14.dp,
                                    ),
                            )
                        }
                    } else if (verifiedMetadata) {
                        ElevatedCard(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .padding(
                                        horizontal = 16.dp,
                                        vertical = 8.dp,
                                    ),
                            shape = sectionShape,
                            colors = CardDefaults.elevatedCardColors(),
                            elevation =
                                CardDefaults.elevatedCardElevation(
                                    defaultElevation = 0.dp,
                                ),
                        ) {
                            Text(
                                stringResource(R.string.verified_metadata),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier =
                                    Modifier.padding(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 14.dp,
                                        bottom = 4.dp,
                                    ),
                            )
                            Text(
                                stringResource(
                                    R.string.verified_metadata_description,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier =
                                    Modifier.padding(
                                        start = 16.dp,
                                        end = 16.dp,
                                        bottom = 14.dp,
                                    ),
                            )
                        }
                    }

                    if (app.screenshotUrls.isNotEmpty()) {
                        if (dataSaver) {
                            Text(
                                stringResource(
                                    R.string.screenshots_hidden_data_saver,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color =
                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier =
                                    Modifier.padding(
                                        horizontal = 16.dp,
                                        vertical = 8.dp,
                                    ),
                            )
                        } else {
                            DetailsScreenshots(app, onScreenshotSelected)
                        }
                    }

                    if (app.antiFeatures.isNotEmpty()) {
                        ElevatedCard(
                            colors =
                                CardDefaults.elevatedCardColors(
                                    containerColor =
                                        MaterialTheme.colorScheme
                                            .errorContainer,
                                    contentColor =
                                        MaterialTheme.colorScheme
                                            .onErrorContainer,
                                ),
                            modifier =
                                Modifier.fillMaxWidth()
                                    .padding(
                                        horizontal = 16.dp,
                                        vertical = 8.dp,
                                    ),
                        ) {
                            Text(
                                stringResource(R.string.anti_features),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier =
                                    Modifier.padding(
                                        horizontal = 16.dp,
                                        vertical = 8.dp,
                                    ),
                            )
                            Column(
                                modifier =
                                    Modifier.padding(
                                        start = 16.dp,
                                        end = 16.dp,
                                        bottom = 14.dp,
                                    ),
                                verticalArrangement =
                                    Arrangement.spacedBy(10.dp),
                            ) {
                                app.antiFeatures.forEach { antiFeature ->
                                    Column(
                                        verticalArrangement =
                                            Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            antiFeature,
                                            style =
                                                MaterialTheme.typography
                                                    .bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        app.antiFeatureReasons[antiFeature]
                                            ?.takeIf { it.isNotBlank() }
                                            ?.let { reason ->
                                                Text(
                                                    reason,
                                                    style =
                                                        MaterialTheme.typography
                                                            .bodySmall,
                                                    color =
                                                        MaterialTheme
                                                            .colorScheme
                                                            .onSurfaceVariant
                                                            .copy(
                                                                alpha = 0.92f,
                                                            ),
                                                )
                                            }
                                    }
                                }
                            }
                        }
                    }

                    ExpandableDescription(app)

                    DetailsExpandableSection(
                        stringResource(R.string.app_information),
                    ) {
                        DetailValueRow(
                            stringResource(R.string.version),
                            app.version,
                        )
                        DetailValueRow(
                            stringResource(R.string.package_name),
                            app.id,
                        )
                        DetailValueRow(
                            stringResource(R.string.source),
                            app.sourceName,
                        )
                        app.license
                            ?.takeIf { it.isNotBlank() }
                            ?.let {
                                DetailValueRow(
                                    stringResource(R.string.license),
                                    it,
                                )
                            }
                        app.minSdk?.let {
                            DetailValueRow(
                                stringResource(R.string.minimum_android_sdk),
                                it.toString(),
                            )
                        }
                        app.targetSdk?.let {
                            DetailValueRow(
                                stringResource(R.string.target_android_sdk),
                                it.toString(),
                            )
                        }
                        app.downloadSize?.let {
                            DetailValueRow(
                                stringResource(R.string.download_size),
                                formatFileSize(it),
                            )
                        }
                        app.downloadCount?.let {
                            DetailValueRow(
                                stringResource(R.string.downloads),
                                it.toString(),
                            )
                        }
                        if (app.nativeCode.isNotEmpty())
                            DetailValueRow(
                                stringResource(R.string.architectures),
                                app.nativeCode.joinToString(),
                            )
                        app.lastUpdatedTimestamp?.let {
                            DetailValueRow(
                                stringResource(R.string.last_updated),
                                formatRelativeAge(it),
                            )
                        }
                        if (
                            installedVersionName != null &&
                                actionLabel == stringResource(R.string.update)
                        ) {
                            TextButton(
                                onClick = onIgnoreUpdateToggle,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    if (isUpdateIgnored)
                                        stringResource(
                                            R.string.stop_ignoring_update,
                                        )
                                    else stringResource(R.string.ignore_update),
                                )
                            }
                        }
                    }

                    app.versionChangelog
                        ?.takeIf { it.isNotBlank() }
                        ?.let { changelog ->
                            ElevatedCard(
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .padding(
                                            horizontal = 16.dp,
                                            vertical = 8.dp,
                                        ),
                                shape = sectionShape,
                                colors = CardDefaults.elevatedCardColors(),
                                elevation =
                                    CardDefaults.elevatedCardElevation(
                                        defaultElevation = 0.dp,
                                    ),
                            ) {
                                Text(
                                    stringResource(
                                        R.string.whats_new_version,
                                        app.version,
                                    ),
                                    style =
                                        MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier =
                                        Modifier.padding(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 14.dp,
                                            bottom = 6.dp,
                                        ),
                                )
                                Text(
                                    changelog,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier =
                                        Modifier.padding(
                                            start = 16.dp,
                                            end = 16.dp,
                                            bottom = 14.dp,
                                        ),
                                )
                            }
                        }

                    if (similarApps.isNotEmpty()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 8.dp),
                        ) {
                            Text(
                                stringResource(R.string.similar_apps),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            LazyRow(
                                contentPadding =
                                    PaddingValues(horizontal = 16.dp),
                                horizontalArrangement =
                                    Arrangement.spacedBy(12.dp),
                            ) {
                                items(
                                    similarApps.take(if (wideDetails) 8 else 6),
                                    key = { it.id },
                                ) { similar ->
                                    ElevatedCard(
                                        onClick = {
                                            onSimilarAppSelected(similar)
                                        },
                                        modifier =
                                            Modifier.width(
                                                if (wideDetails) 220.dp
                                                else 188.dp,
                                            ),
                                        colors =
                                            CardDefaults.elevatedCardColors(),
                                        elevation =
                                            CardDefaults.elevatedCardElevation(
                                                defaultElevation = 0.dp,
                                            ),
                                    ) {
                                        Row(
                                            Modifier.padding(12.dp),
                                            verticalAlignment =
                                                Alignment.CenterVertically,
                                            horizontalArrangement =
                                                Arrangement.spacedBy(10.dp),
                                        ) {
                                            DetailsAppIcon(
                                                similar,
                                                if (wideDetails) 52 else 46,
                                            )
                                            Column(
                                                Modifier.weight(1f),
                                                verticalArrangement =
                                                    Arrangement.spacedBy(3.dp),
                                            ) {
                                                Text(
                                                    similar.name,
                                                    style =
                                                        MaterialTheme.typography
                                                            .titleSmall,
                                                    fontWeight =
                                                        FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow =
                                                        TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    similar.summary.ifBlank {
                                                        similar.id
                                                    },
                                                    style =
                                                        MaterialTheme.typography
                                                            .bodySmall,
                                                    color =
                                                        MaterialTheme
                                                            .colorScheme
                                                            .onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow =
                                                        TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    similar.sourceName,
                                                    style =
                                                        MaterialTheme.typography
                                                            .labelSmall,
                                                    color =
                                                        MaterialTheme
                                                            .colorScheme
                                                            .onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow =
                                                        TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (
                        app.donationUrls.isNotEmpty() ||
                            !app.liberapay.isNullOrBlank() ||
                            !app.openCollective.isNullOrBlank() ||
                            !app.bitcoin.isNullOrBlank() ||
                            !app.litecoin.isNullOrBlank() ||
                            developerFunding != null
                    ) {
                        ElevatedCard(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .padding(
                                        horizontal = 16.dp,
                                        vertical = 8.dp,
                                    ),
                            shape = sectionShape,
                            colors = CardDefaults.elevatedCardColors(),
                            elevation =
                                CardDefaults.elevatedCardElevation(
                                    defaultElevation = 0.dp,
                                ),
                        ) {
                            Text(
                                stringResource(R.string.donations),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier =
                                    Modifier.padding(
                                        horizontal = 16.dp,
                                        vertical = 8.dp,
                                    ),
                            )
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding =
                                    PaddingValues(horizontal = 16.dp),
                                horizontalArrangement =
                                    Arrangement.spacedBy(
                                        4.dp,
                                        Alignment.CenterHorizontally,
                                    ),
                                verticalAlignment = Alignment.Top,
                            ) {
                                items(app.donationUrls, key = { it }) { url ->
                                    DetailActionItem(
                                        stringResource(R.string.donation_link),
                                        Icons.Filled.Favorite,
                                    ) {
                                        onOpenUri(url)
                                    }
                                }
                                app.liberapay?.let { value ->
                                    item("liberapay") {
                                        val url =
                                            fundingUrl(
                                                "https://liberapay.com/",
                                                value,
                                            )
                                        DetailActionItem(
                                            stringResource(R.string.liberapay),
                                            Icons.Filled.Paid,
                                        ) {
                                            onOpenUri(url)
                                        }
                                    }
                                }
                                app.openCollective?.let { value ->
                                    item("opencollective") {
                                        val url =
                                            fundingUrl(
                                                "https://opencollective.com/",
                                                value,
                                            )
                                        DetailActionItem(
                                            stringResource(
                                                R.string.open_collective,
                                            ),
                                            Icons.Filled.Groups,
                                        ) {
                                            onOpenUri(url)
                                        }
                                    }
                                }
                                app.bitcoin?.let { value ->
                                    item("bitcoin") {
                                        DetailActionItem(
                                            stringResource(R.string.bitcoin),
                                            Icons.Filled.CurrencyBitcoin,
                                        ) {
                                            onOpenUri(
                                                cryptoUri("bitcoin", value),
                                            )
                                        }
                                    }
                                }
                                app.litecoin?.let { value ->
                                    item("litecoin") {
                                        DetailActionItem(
                                            stringResource(R.string.litecoin),
                                            Icons.Filled.AttachMoney,
                                        ) {
                                            onOpenUri(
                                                cryptoUri("litecoin", value),
                                            )
                                        }
                                    }
                                }
                                developerFunding?.donateUrl?.let { value ->
                                    item("developer_donate") {
                                        DetailActionItem(
                                            stringResource(
                                                R.string.donation_link,
                                            ),
                                            Icons.Filled.Favorite,
                                        ) {
                                            onOpenUri(value)
                                        }
                                    }
                                }
                                developerFunding?.liberapay?.let { value ->
                                    item("developer_liberapay") {
                                        DetailActionItem(
                                            stringResource(R.string.liberapay),
                                            Icons.Filled.Paid,
                                        ) {
                                            onOpenUri(value)
                                        }
                                    }
                                }
                                developerFunding?.openCollective?.let { value ->
                                    item("developer_opencollective") {
                                        DetailActionItem(
                                            stringResource(
                                                R.string.open_collective,
                                            ),
                                            Icons.Filled.Groups,
                                        ) {
                                            onOpenUri(value)
                                        }
                                    }
                                }
                            }
                            developerFunding
                                ?.cryptoAddresses
                                ?.takeIf { it.isNotEmpty() }
                                ?.let { addresses ->
                                    HorizontalDivider(
                                        Modifier.padding(horizontal = 16.dp),
                                    )
                                    Column(
                                        Modifier.padding(
                                            horizontal = 16.dp,
                                            vertical = 8.dp,
                                        ),
                                        verticalArrangement =
                                            Arrangement.spacedBy(6.dp),
                                    ) {
                                        addresses.forEach { (method, address) ->
                                            DetailCryptoAddress(
                                                method = method,
                                                address = address,
                                            )
                                        }
                                    }
                                }
                            Spacer(Modifier.height(8.dp))
                        }
                    }

                    DetailsExpandableSection(stringResource(R.string.links)) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement =
                                Arrangement.spacedBy(
                                    4.dp,
                                    Alignment.CenterHorizontally,
                                ),
                            verticalAlignment = Alignment.Top,
                        ) {
                            app.websiteUrl?.let { url ->
                                item("website") {
                                    DetailActionItem(
                                        stringResource(R.string.website),
                                        Icons.Filled.Language,
                                    ) {
                                        onOpenUri(url)
                                    }
                                }
                            }
                            app.issueTrackerUrl?.let { url ->
                                item("issues") {
                                    DetailActionItem(
                                        stringResource(R.string.issue_tracker),
                                        Icons.Filled.BugReport,
                                    ) {
                                        onOpenUri(url)
                                    }
                                }
                            }
                            app.changelogUrl?.let { url ->
                                item("changelog") {
                                    DetailActionItem(
                                        stringResource(R.string.changelog),
                                        Icons.Filled.History,
                                    ) {
                                        onOpenUri(url)
                                    }
                                }
                            }
                            app.translationUrl?.let { url ->
                                item("translation") {
                                    DetailActionItem(
                                        stringResource(R.string.translation),
                                        Icons.Filled.Translate,
                                    ) {
                                        onOpenUri(url)
                                    }
                                }
                            }
                            app.sourceCodeUrl?.let { url ->
                                item("source") {
                                    DetailActionItem(
                                        stringResource(R.string.source_code),
                                        Icons.Filled.Code,
                                    ) {
                                        onOpenUri(url)
                                    }
                                }
                            }
                            item("share") {
                                DetailActionItem(
                                    stringResource(R.string.share),
                                    Icons.Filled.Share,
                                ) {
                                    onShare(app)
                                }
                            }
                        }
                        app.license?.let {
                            DetailValueRow(stringResource(R.string.license), it)
                        }
                    }

                    if (
                        !app.authorName.isNullOrBlank() ||
                            !app.authorEmail.isNullOrBlank() ||
                            !app.authorWebsite.isNullOrBlank()
                    ) {
                        DetailsExpandableSection(
                            stringResource(R.string.developer_contact),
                        ) {
                            developerProfile?.let { developer ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .padding(
                                            horizontal = 16.dp,
                                            vertical = 8.dp,
                                        ),
                                    verticalAlignment =
                                        Alignment.CenterVertically,
                                    horizontalArrangement =
                                        Arrangement.spacedBy(12.dp),
                                ) {
                                    DeveloperAvatar(
                                        developer.avatarUrl,
                                        developer.displayName,
                                        52.dp,
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            developer.displayName,
                                            style =
                                                MaterialTheme.typography
                                                    .titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (developer.verified)
                                            Text(
                                                stringResource(
                                                    R.string.verified_developer,
                                                ),
                                                style =
                                                    MaterialTheme.typography
                                                        .labelMedium,
                                                color =
                                                    MaterialTheme.colorScheme
                                                        .primary,
                                            )
                                    }
                                }
                            }
                                ?: app.authorName?.let {
                                    DetailValueRow(
                                        stringResource(R.string.author),
                                        it,
                                    )
                                }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.Top,
                            ) {
                                app.authorWebsite?.let {
                                    DetailActionItem(
                                        stringResource(R.string.author_website),
                                        Icons.Filled.Language,
                                    ) {
                                        onOpenUri(it)
                                    }
                                }
                                app.authorEmail?.let {
                                    DetailActionItem(
                                        stringResource(R.string.email),
                                        Icons.Filled.Email,
                                    ) {
                                        onOpenUri("mailto:$it")
                                    }
                                }
                            }
                        }
                    }

                    DetailsExpandableSection(
                        stringResource(R.string.technical_info),
                    ) {
                        DetailValueRow(
                            stringResource(R.string.package_label, app.id),
                            app.id,
                        )
                        DetailValueRow(
                            stringResource(
                                R.string.version_with_code,
                                app.version,
                                app.versionCode,
                            ),
                            app.version,
                        )
                        DetailValueRow(
                            stringResource(R.string.source),
                            app.sourceName,
                        )
                        DetailValueRow(
                            stringResource(R.string.app_information),
                            if (app.closedSource)
                                stringResource(R.string.closed_source)
                            else stringResource(R.string.open_source),
                        )
                        app.lastUpdatedTimestamp?.let {
                            DetailValueRow(
                                stringResource(R.string.last_updated),
                                formatRelativeAge(it),
                            )
                        }
                        app.downloadSize?.let {
                            DetailValueRow(
                                stringResource(R.string.download_size),
                                formatBytes(it),
                            )
                        }
                        app.minSdk?.let {
                            DetailValueRow(
                                stringResource(R.string.minimum_android_sdk),
                                it.toString(),
                            )
                        }
                        app.targetSdk?.let {
                            DetailValueRow(
                                stringResource(R.string.target_android_sdk),
                                it.toString(),
                            )
                        }
                        if (app.nativeCode.isNotEmpty())
                            DetailValueRow(
                                stringResource(
                                    R.string.supported_architectures,
                                ),
                                app.nativeCode.joinToString(", "),
                            )
                        DetailValueRow(
                            stringResource(R.string.security_status),
                            when {
                                app.signerSha256.isNotEmpty() &&
                                    !app.expectedSha256.isNullOrBlank() ->
                                    stringResource(
                                        R.string.signature_available,
                                    ) +
                                        " • " +
                                        stringResource(R.string.hash_available)
                                app.signerSha256.isNotEmpty() ->
                                    stringResource(R.string.signature_available)
                                !app.expectedSha256.isNullOrBlank() ->
                                    stringResource(R.string.hash_available)
                                else ->
                                    stringResource(
                                        R.string.no_verification_metadata,
                                    )
                            },
                        )
                        if (app.signerSha256.isNotEmpty())
                            DetailValueRow(
                                stringResource(R.string.signing_certificate),
                                app.signerSha256.joinToString("\n"),
                            )
                        if (app.expectedSha256 != null)
                            DetailValueRow(
                                stringResource(R.string.apk_sha256),
                                app.expectedSha256,
                            )
                        if (app.permissions.isNotEmpty())
                            DetailValueRow(
                                stringResource(R.string.permissions),
                                app.permissions.sorted().joinToString("\n"),
                            )
                    }

                    AppRatingSection(app.id)

                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun formatFileSize(bytes: Long): String =
    when {
        bytes >= 1_073_741_824L ->
            stringResource(R.string.file_size_gb, bytes / 1_073_741_824.0)
        bytes >= 1_048_576L ->
            stringResource(R.string.file_size_mb, bytes / 1_048_576.0)
        bytes >= 1024L -> stringResource(R.string.file_size_kb, bytes / 1024.0)
        else -> stringResource(R.string.file_size_bytes, bytes)
    }

@Composable
private fun formatRelativeAge(timestamp: Long): String {
    val age = (System.currentTimeMillis() - timestamp).coerceAtLeast(0L)
    val days = age / 86_400_000L
    return when {
        days == 0L -> stringResource(R.string.metric_today)
        days == 1L -> stringResource(R.string.relative_age_one_day)
        days < 30L -> stringResource(R.string.relative_age_days, days)
        days < 60L -> stringResource(R.string.relative_age_one_month)
        days < 365L -> stringResource(R.string.relative_age_months, days / 30L)
        days < 730L -> stringResource(R.string.relative_age_one_year)
        else -> stringResource(R.string.relative_age_years, days / 365L)
    }
}

@Composable private fun formatBytes(bytes: Long): String = formatFileSize(bytes)

private fun fundingUrl(base: String, value: String): String {
    val trimmed = value.trim()
    if (
        trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
    ) {
        return trimmed
    }
    return base + trimmed.trim('/')
}

private fun cryptoUri(scheme: String, value: String): String {
    val trimmed = value.trim()
    if (trimmed.startsWith("$scheme:", ignoreCase = true)) return trimmed
    if (
        trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
    )
        return trimmed
    return "$scheme:$trimmed"
}

@Composable
private fun AppDetailsHeader(
    app: StoreApp,
    variants: List<StoreApp>,
    installedVersionName: String?,
    actionLabel: String,
    showAction: Boolean,
    installing: Boolean,
    progress: Int,
    onAction: () -> Unit,
    onSourceSelected: (StoreApp) -> Unit,
    onDeveloperSelected: (String) -> Unit,
    rating: com.freetime.lumastore.data.AppRatingSummary?,
    actionShape: androidx.compose.ui.graphics.Shape,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DetailsAppIcon(app = app, size = 64)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                app.name,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            app.authorName
                ?.takeIf { it.isNotBlank() }
                ?.let { author ->
                    Text(
                        stringResource(R.string.by_author, author),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        modifier =
                            Modifier.clickable { onDeveloperSelected(author) },
                    )
                }
            Text(
                stringResource(
                    R.string.app_version_source,
                    app.version,
                    app.sourceName,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color =
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(
                        alpha = 0.92f,
                    ),
            )
            installedVersionName?.let {
                Text(
                    stringResource(R.string.installed_version, it),
                    style = MaterialTheme.typography.bodySmall,
                    color =
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(
                            alpha = 0.92f,
                        ),
                )
            }
        }
    }
    if (app.summary.isNotBlank())
        Text(
            app.summary,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rating
            ?.takeIf { it.count > 0 }
            ?.let {
                DetailMetric(
                    value =
                        stringResource(R.string.rating_stars_value, it.average),
                    label = stringResource(R.string.ratings_count, it.count),
                    modifier = Modifier.weight(1f),
                )
            }
        app.downloadCount?.let {
            DetailMetric(
                value = formatCompactMetric(it),
                label = stringResource(R.string.downloads),
                modifier = Modifier.weight(1f),
            )
        }
        app.lastUpdatedTimestamp?.let {
            DetailMetric(
                value = formatRelativeAge(it),
                label = stringResource(R.string.last_updated),
                modifier = Modifier.weight(1f),
            )
        }
    }
    if (app.categories.isNotEmpty()) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
        ) {
            items(app.categories, key = { it }) { category ->
                AssistChip(onClick = {}, label = { Text(category) })
            }
        }
    }
    if (variants.size > 1) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                stringResource(R.string.choose_source),
                style = MaterialTheme.typography.labelMedium,
                color =
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(
                        alpha = 0.92f,
                    ),
            )
            Spacer(Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(variants, key = { it.sourceName }) { variant ->
                    FilterChip(
                        selected = variant.sourceName == app.sourceName,
                        onClick = { onSourceSelected(variant) },
                        label = { Text(variant.sourceName) },
                    )
                }
            }
        }
    }
    if (installing) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                stringResource(R.string.install_progress, progress),
                style = MaterialTheme.typography.bodyMedium,
                color =
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(
                        alpha = 0.92f,
                    ),
            )
            Spacer(Modifier.height(6.dp))
            if (progress > 0)
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
            else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    } else if (showAction) {
        val modifier =
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        if (actionLabel == stringResource(R.string.open)) {
            OutlinedButton(
                onClick = onAction,
                modifier = modifier,
                shape = actionShape,
            ) {
                Text(actionLabel)
            }
        } else {
            Button(
                onClick = onAction,
                modifier = modifier,
                shape = actionShape,
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun DetailMetric(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = Color.Transparent,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun formatCompactMetric(value: Long): String =
    when {
        value >= 1_000_000L ->
            stringResource(R.string.metric_millions_plus, value / 1_000_000L)
        value >= 1_000L ->
            stringResource(R.string.metric_thousands_plus, value / 1_000L)
        else -> value.toString()
    }

@Composable
private fun DetailsScreenshots(
    app: StoreApp,
    onScreenshotSelected: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(
            stringResource(R.string.screenshots),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
        ) {
            items(app.screenshotUrls, key = { it }) { url ->
                AsyncImage(
                    model = url,
                    contentDescription =
                        stringResource(R.string.screenshot_of, app.name),
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier.width(150.dp)
                            .height(268.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onScreenshotSelected(url) },
                )
            }
        }
    }
}

@Composable
private fun ExpandableDescription(app: StoreApp) {
    val text =
        app.description.ifBlank {
            app.summary.ifBlank {
                stringResource(R.string.no_description_available)
            }
        }
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .animateContentSize()
                .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = TextOverflow.Ellipsis,
        )
        TextButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (expanded) stringResource(R.string.less)
                else stringResource(R.string.more),
            )
        }
    }
}

@Composable
private fun DetailsExpandableSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    var expanded by rememberSaveable(title) { mutableStateOf(false) }
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        val shape = MaterialTheme.shapes.medium
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            colors = CardDefaults.elevatedCardColors(),
            elevation =
                CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
        ) {
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .clickable { expanded = !expanded }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    if (expanded) stringResource(R.string.symbol_collapse)
                    else stringResource(R.string.symbol_expand),
                )
            }
            if (expanded) {
                HorizontalDivider()
                Column(
                    modifier =
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun DetailValueRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color =
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.92f),
        )
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun DetailActionItem(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier.widthIn(min = 56.dp, max = 76.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

@Composable
private fun DetailActionRow(
    label: String,
    value: String,
    icon: ImageVector = Icons.Filled.OpenInNew,
    onClick: () -> Unit,
) {
    // Keep URLs, wallet addresses and e-mail addresses out of the visible UI.
    // The complete target is still used by the click action.
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun DetailCryptoAddress(method: String, address: String) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                method
                    .substringBefore("::")
                    .replace('_', ' ')
                    .replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelLarge,
            )
            method
                .substringAfter("::", "")
                .takeIf { it.isNotBlank() }
                ?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            Text(
                address,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(
            onClick = {
                val clipboard =
                    context.getSystemService(
                        android.content.Context.CLIPBOARD_SERVICE,
                    ) as android.content.ClipboardManager
                clipboard.setPrimaryClip(
                    android.content.ClipData.newPlainText(method, address),
                )
            },
        ) {
            Text(stringResource(R.string.copy))
        }
    }
}

@Composable
private fun DetailsAppIcon(app: StoreApp, size: Int) {
    if (app.iconUrl != null) {
        FallbackAppIcon(app = app, size = size)
    } else {
        Box(
            modifier =
                Modifier.size(size.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                app.name.take(1).uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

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

@Composable
private fun AppRatingSection(identifier: String) {
    var average by remember(identifier) { mutableStateOf(0.0) }
    var count by remember(identifier) { mutableStateOf(0) }
    var myRating by remember(identifier) { mutableStateOf<Int?>(null) }
    var reviewText by remember(identifier) { mutableStateOf("") }
    var signedIn by remember(identifier) { mutableStateOf(false) }
    var error by remember(identifier) { mutableStateOf<String?>(null) }
    var publicReviews by
        remember(identifier) {
            mutableStateOf<List<PublicAppReview>>(emptyList())
        }
    var reviewsLoading by remember(identifier) { mutableStateOf(true) }
    var reviewSort by remember(identifier) { mutableStateOf("newest") }
    val scope = rememberCoroutineScope()

    fun refreshSummary() {
        scope.launch {
            runCatching { LumaStoreApi.ratings(identifier) }
                .onSuccess {
                    average = it.average
                    count = it.count
                }
            runCatching { LumaStoreApi.publicReviews(identifier, reviewSort) }
                .onSuccess { publicReviews = it }
        }
    }

    LaunchedEffect(identifier) {
        runCatching { LumaStoreApi.ratings(identifier) }
            .onSuccess {
                average = it.average
                count = it.count
            }
        reviewsLoading = true
        runCatching { LumaStoreApi.publicReviews(identifier, reviewSort) }
            .onSuccess { publicReviews = it }
            .onFailure { error = it.message }
        reviewsLoading = false
        supabase.auth.awaitInitialization()
        supabase.auth.sessionStatus.collect {
            signedIn = supabase.auth.currentSessionOrNull() != null
            if (signedIn) {
                runCatching { LumaStoreApi.myRating(identifier) }
                    .onSuccess {
                        myRating = it.rating
                        reviewText = it.reviewText.orEmpty()
                        error = null
                    }
                    .onFailure { error = it.message }
            } else {
                myRating = null
                reviewText = ""
            }
        }
    }

    ElevatedCard(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        colors =
            CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.ratings),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(R.string.rating_summary, average, count),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (signedIn) {
                Text(
                    stringResource(R.string.your_rating),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { value ->
                        Icon(
                            imageVector =
                                if (value <= (myRating ?: 0)) Icons.Filled.Star
                                else Icons.Outlined.Star,
                            contentDescription =
                                stringResource(
                                    R.string.rating_out_of_five,
                                    value,
                                ),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier =
                                Modifier.size(36.dp).clickable {
                                    myRating = value
                                },
                        )
                    }
                }
                OutlinedTextField(
                    value = reviewText,
                    onValueChange = { if (it.length <= 2000) reviewText = it },
                    label = { Text(stringResource(R.string.review_optional)) },
                    supportingText = {
                        Text(
                            stringResource(
                                R.string.character_count,
                                reviewText.length,
                                2000,
                            ),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6,
                )
                Button(
                    onClick = {
                        val rating = myRating ?: return@Button
                        scope.launch {
                            error = null
                            runCatching {
                                LumaStoreApi.setMyRating(
                                    identifier,
                                    rating,
                                    reviewText,
                                )
                            }
                                .onSuccess {
                                    myRating = it.rating
                                    reviewText = it.reviewText.orEmpty()
                                    refreshSummary()
                                }
                                .onFailure { error = it.message }
                        }
                    },
                    enabled = myRating != null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.save_review))
                }
                if (myRating != null) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                error = null
                                runCatching {
                                    LumaStoreApi.deleteMyRating(identifier)
                                }
                                    .onSuccess {
                                        myRating = null
                                        reviewText = ""
                                        refreshSummary()
                                    }
                                    .onFailure { error = it.message }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.delete_review))
                    }
                }
            } else
                Text(
                    stringResource(R.string.rating_sign_in),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            HorizontalDivider()
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.community_reviews),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = reviewSort == "newest",
                    onClick = {
                        reviewSort = "newest"
                        scope.launch {
                            reviewsLoading = true
                            runCatching {
                                LumaStoreApi.publicReviews(
                                    identifier,
                                    "newest",
                                )
                            }
                                .onSuccess { publicReviews = it }
                                .onFailure { error = it.message }
                            reviewsLoading = false
                        }
                    },
                    label = { Text(stringResource(R.string.newest)) },
                )
                FilterChip(
                    selected = reviewSort == "highest",
                    onClick = {
                        reviewSort = "highest"
                        scope.launch {
                            reviewsLoading = true
                            runCatching {
                                LumaStoreApi.publicReviews(
                                    identifier,
                                    "highest",
                                )
                            }
                                .onSuccess { publicReviews = it }
                                .onFailure { error = it.message }
                            reviewsLoading = false
                        }
                    },
                    label = { Text(stringResource(R.string.highest_rated)) },
                )
            }
            if (reviewsLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else if (publicReviews.isEmpty()) {
                Text(
                    stringResource(R.string.no_public_reviews),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                publicReviews.forEach { review ->
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            (1..5).forEach { value ->
                                Icon(
                                    imageVector =
                                        if (value <= review.rating)
                                            Icons.Filled.Star
                                        else Icons.Outlined.Star,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Text(review.reviewText)
                        review.updatedAt?.take(10)?.let {
                            Text(
                                stringResource(R.string.review_updated, it),
                                style = MaterialTheme.typography.bodySmall,
                                color =
                                    MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            error?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
