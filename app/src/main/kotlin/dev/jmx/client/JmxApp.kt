package dev.jmx.client

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.jmx.client.core.result.JmxResult
import dev.jmx.client.core.result.toUserMessage
import dev.jmx.client.effect.BlurredBar
import dev.jmx.client.effect.FloatingNavBarStyle
import dev.jmx.client.effect.LocalFlatBars
import dev.jmx.client.gemini.GeminiDock
import dev.jmx.client.gemini.GeminiDockItem
import dev.jmx.client.effect.TopBarBlurStyle
import dev.jmx.client.effect.rememberBarBackdrop
import dev.jmx.client.effect.BlurredFloatingNavigationBar
import dev.jmx.client.effect.liquid.IosLiquidGlassNavigationBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.NavigationRailValue
import top.yukonga.miuix.kmp.basic.rememberNavigationRailState
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Contacts
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.Home
import top.yukonga.miuix.kmp.icon.extended.Settings
import top.yukonga.miuix.kmp.icon.extended.Notes
import top.yukonga.miuix.kmp.icon.basic.Search
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun JmxApp(
    themeMode: AppThemeMode,
    onThemeModeChanged: (AppThemeMode) -> Unit,
) {
    val tabs = remember {
        listOf(
            JmxTab("首页", MiuixIcons.Home),
            JmxTab("书架", MiuixIcons.Notes),
            JmxTab("我的", MiuixIcons.Contacts),
        )
    }
    val mainPagerState = rememberJmxMainPagerState(tabs.size)
    val liquidNavigationItems = remember(tabs) {
        tabs.map { NavigationItem(it.label, it.icon) }
    }
    val geminiDockItems = remember(tabs) { tabs.map { GeminiDockItem(it.label, it.icon) } }
    val routeStack = remember { navBackStackOf(JmxRoute.MAIN) }

    val context = LocalContext.current
    val applicationContext = context.applicationContext
    val uriHandler = LocalUriHandler.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val homeRepository = remember(applicationContext) { HomeRepository(applicationContext) }
    val discoveryRepository = remember(homeRepository) { DiscoveryRepository(homeRepository) }
    val updateManager = remember(applicationContext) { AppUpdateManager(applicationContext) }
    val updateState by updateManager.state.collectAsState()
    val accountRepository = remember(homeRepository, applicationContext) {
        AccountRepository(applicationContext, homeRepository.core)
    }
    val detailRepository = remember(homeRepository, accountRepository) {
        AlbumDetailRepository(homeRepository.core, accountRepository)
    }
    val readerRepository = remember(homeRepository, applicationContext) {
        ComicReaderRepository(applicationContext, homeRepository.core)
    }
    val accountDataRepository = remember(homeRepository, accountRepository) {
        AccountDataRepository(homeRepository.core, homeRepository, accountRepository)
    }
    val settingsRepository = remember(homeRepository, applicationContext) {
        AppSettingsRepository(applicationContext, homeRepository.core, homeRepository)
    }
    var topBarBlurStyle by remember(settingsRepository) {
        mutableStateOf(settingsRepository.topBarBlurStyle())
    }
    var liquidGlassNavBar by remember(settingsRepository) {
        mutableStateOf(settingsRepository.liquidGlassNavBarEnabled())
    }
    var floatingNavBarStyle by remember(settingsRepository) {
        mutableStateOf(settingsRepository.floatingNavBarStyle())
    }
    var favoriteSortOrder by remember(settingsRepository) {
        mutableStateOf(settingsRepository.favoriteSortOrder())
    }
    var favoriteSortDirection by remember(settingsRepository) {
        mutableStateOf(settingsRepository.favoriteSortDirection())
    }
    val bookshelfRepository = remember(applicationContext) {
        BookshelfRepository(applicationContext)
    }
    val coroutineScope = rememberCoroutineScope()
    val albumUpdateCenter = remember(
        applicationContext,
        homeRepository,
        bookshelfRepository,
        accountDataRepository,
    ) {
        AlbumUpdateCenter(
            context = applicationContext,
            core = homeRepository.core,
            bookshelfRepository = bookshelfRepository,
            accountDataRepository = accountDataRepository,
            scope = coroutineScope,
        )
    }
    val albumUpdateRecords by albumUpdateCenter.records.collectAsState()

    // 收藏成员单独订阅：角标只数收藏里的更新，得在收藏集合变化时重算。
    val albumFavoriteIds by albumUpdateCenter.favoriteAlbumIds.collectAsState()
    val scanningAlbumUpdates by albumUpdateCenter.scanning.collectAsState()
    val albumUpdateSummary = remember(albumUpdateRecords, scanningAlbumUpdates) {
        val pending = albumUpdateRecords.values.count(AlbumUpdateRecord::hasUpdate)
        when {
            scanningAlbumUpdates -> "正在检查书架与收藏中的漫画"
            albumUpdateRecords.isEmpty() -> "还没有检查过"
            pending > 0 -> "$pending 部漫画有更新"
            else -> "已跟踪 ${albumUpdateRecords.size} 部漫画，暂无更新"
        }
    }

    val offlineManager = remember(applicationContext) { OfflineDownloadManager.get(applicationContext) }
    val offlineAlbums by offlineManager.albums.collectAsState()
    val offlineReady by offlineManager.ready.collectAsState()
    val offlineError by offlineManager.initializationError.collectAsState()
    val offlineProgress = remember(applicationContext) { OfflineReadingProgressStore(applicationContext) }
    var offlineBusy by remember { mutableStateOf(false) }
    var exportIds by remember { mutableStateOf<Set<String>?>(null) }
    var detailOfflineManifest by remember { mutableStateOf<ReaderOfflineManifest?>(null) }

    fun enqueueDownload(request: Triple<HomeAlbum, dev.jmx.client.core.api.AlbumDetail, Set<String>>) {
        coroutineScope.launch {
            try {
                offlineManager.enqueue(request.first, request.second, request.third)
                Toast.makeText(context, "已加入离线下载", Toast.LENGTH_SHORT).show()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Toast.makeText(context, failure.message ?: "无法启动下载", Toast.LENGTH_LONG).show()
            }
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Toast.makeText(context, "通知未开启，可在离线下载页查看进度", Toast.LENGTH_LONG).show()
    }
    fun requestDownload(album: HomeAlbum, detail: dev.jmx.client.core.api.AlbumDetail, ids: Set<String>) {
        enqueueDownload(Triple(album, detail, ids.toSet()))
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    fun downloadOperation(block: suspend () -> Unit) {
        if (offlineBusy) return
        offlineBusy = true
        coroutineScope.launch {
            try { block() }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (failure: Exception) { Toast.makeText(context, failure.message ?: "下载操作失败", Toast.LENGTH_LONG).show() }
            finally { offlineBusy = false }
        }
    }
    LaunchedEffect(offlineManager) {
        try { offlineManager.recoverPendingDownloads() }
        catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { Toast.makeText(context, "下载任务恢复失败，可在离线下载页重试", Toast.LENGTH_LONG).show() }
    }
    var accountProfile by remember(accountRepository) { mutableStateOf(accountRepository.restore()) }
    LaunchedEffect(albumUpdateCenter, accountProfile?.id, accountProfile?.username) { albumUpdateCenter.loadSnapshot() }
    var accountSessionRevision by rememberSaveable { mutableIntStateOf(0) }
    val favoriteSelection = remember(accountSessionRevision, accountProfile?.id) { FavoriteCollectionSelection() }
    val historyRemoval = remember(accountSessionRevision, accountProfile?.id) { HistoryRemovalController() }
    var showLogin by rememberSaveable { mutableStateOf(false) }
    var loginSubmitting by remember { mutableStateOf(false) }
    var loginFailure by remember { mutableStateOf<LoginUiFailure?>(null) }
    var pendingProtectedPage by remember { mutableStateOf<JmxRoute?>(null) }
    var autoCheckIn by rememberSaveable { mutableStateOf(settingsRepository.autoCheckInEnabled()) }
    var accountSessionRestored by remember { mutableStateOf(false) }
    var foregroundRevision by remember { mutableIntStateOf(0) }
    var homeState by remember { mutableStateOf<HomeUiState>(HomeUiState.Loading) }
    var homeRequestId by rememberSaveable { mutableIntStateOf(0) }
    var isHomeRefreshing by remember { mutableStateOf(false) }
    // 首页分类的分页状态提到这里：顶栏标签行与首页内容区共用同一个 PagerState，
    // 标签指示器直接跟随分页进度，不再靠两份状态互相回写（那会滞后到分页停稳之后）。
    val homePagerState = rememberPagerState {
        (homeState as? HomeUiState.Content)?.categories?.size ?: 0
    }
    var pendingLoadMoreCategoryId by remember { mutableStateOf<String?>(null) }
    // 返回键的转场守卫：pop 之后的一小段时间内吞掉返回，避免"连按两下直接退出 App"。
    var backGuardUntil by remember { mutableLongStateOf(0L) }
    var detailRequest by remember { mutableStateOf<AlbumDetailTransitionRequest?>(null) }
    var readerRequest by remember { mutableStateOf<ReaderLaunchRequest?>(null) }
    var bookshelfRevision by remember { mutableIntStateOf(0) }
    // 从分组序列页点了某个分组：书架重建后由它把分页落到那一格，消费完立刻清空。
    var pendingBookshelfGroupId by remember { mutableStateOf<String?>(null) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var pendingSearchQuery by rememberSaveable { mutableStateOf<String?>(null) }
    val activeTab = mainPagerState.selectedPage.coerceIn(0, tabs.lastIndex)
    val searchTransition = updateTransition(searchExpanded && activeTab == 0, label = "HomeSearchTransition")
    val searchTransitionProgress by searchTransition.animateFloat(
        transitionSpec = { tween(240, easing = FastOutSlowInEasing) },
        label = "HomeSearchProgress",
    ) { visible -> if (visible) 1f else 0f }
    // "有没有动画在跑"单独取成布尔。搜索展开/收起的 240ms 里进度是逐帧变的，
    // 但真正影响输入可用性的只有"彻底停稳没有"。直接在组合期读那个小数，
    // 等于这 240ms 内把 JmxApp 整棵树（三个页签的 Scaffold 都在里面）逐帧重组一遍。
    val searchSettled by remember(searchTransition) {
        derivedStateOf { searchTransition.currentState == searchTransition.targetState }
    }

    fun requestLogin() {
        loginFailure = null
        showLogin = true
    }

    fun navigateAccount(page: JmxRoute) {
        // 全栈判重：miuix-nav 要求 key 在整条栈里唯一（重复 key 会在 reconcile 阶段被拒），
        // 只查栈顶的话，以后出现"从详情跳搜索再跳设置"这类路径就会踩到。
        if (page in routeStack) return
        routeStack.add(page)
    }

    fun navigateAccountBack() {
        if (routeStack.size > 1) {
            routeStack.removeAt(routeStack.lastIndex)
            // 记一下"刚弹过一页"：pop 是同步的，转场动画却还要放 500ms。
            // 这段时间里再按一次返回，栈已经变成 1，没人接这个事件 → 直接退出 App。
            backGuardUntil = SystemClock.uptimeMillis() + BACK_GUARD_MILLIS
        } else if (activeTab == ACCOUNT_TAB_INDEX) {
            mainPagerState.animateToPage(0)
        }
    }

    fun openProtectedAccountPage(page: JmxRoute) {
        when {
            accountProfile != null -> navigateAccount(page)
            // 会话还在后台恢复：本地有凭据就说明用户并没有退出登录，此时弹登录框只是打断他。
            // 记下目标页，恢复完成后由下面的 LaunchedEffect 接着跳过去。
            !accountSessionRestored && accountRepository.hasStoredCredentials() -> {
                pendingProtectedPage = page
            }
            else -> {
                pendingProtectedPage = page
                requestLogin()
            }
        }
    }

    // 退出转场还没落定的这段时间里，返回键必须被吞掉：
    // 否则第二次按下时 routeStack 已经是 1，NavDisplay 的返回处理器失效，
    // 事件落到 Activity 默认行为上 —— 整个 App 直接被关掉。
    val backGuarding = backGuardUntil > SystemClock.uptimeMillis()
    LaunchedEffect(backGuardUntil) {
        val until = backGuardUntil
        if (until == 0L) return@LaunchedEffect
        delay((until - SystemClock.uptimeMillis()).coerceAtLeast(0L))
        backGuardUntil = 0L
    }
    BackHandler(enabled = routeStack.size == 1 && (activeTab == ACCOUNT_TAB_INDEX || backGuarding)) {
        if (backGuarding) return@BackHandler
        navigateAccountBack()
    }

    LaunchedEffect(mainPagerState.pagerState.currentPage) {
        mainPagerState.syncPage()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) foregroundRevision++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(accountRepository) {
        try {
            accountRepository.restoreSession()?.let { accountProfile = it }
        } finally {
            accountSessionRestored = true
        }
        // 恢复期间用户点过收藏/历史：现在才知道该直接放行还是确实需要手动登录。
        val pending = pendingProtectedPage ?: return@LaunchedEffect
        if (accountProfile != null) {
            pendingProtectedPage = null
            navigateAccount(pending)
        } else if (!showLogin) {
            requestLogin()
        }
    }

    LaunchedEffect(
        accountProfile?.id,
        autoCheckIn,
        accountSessionRestored,
        foregroundRevision,
        accountDataRepository,
        settingsRepository,
    ) {
        val profile = accountProfile
        if (profile == null || !autoCheckIn || !accountSessionRestored) return@LaunchedEffect
        val checkInAccountId = "${profile.id}:${profile.username}"
        if (settingsRepository.autoCheckInCompletedToday(checkInAccountId)) return@LaunchedEffect
        when (accountDataRepository.autoCheckIn(profile)) {
            AutoCheckInResult.COMPLETED, AutoCheckInResult.ALREADY_SIGNED -> {
                if (accountProfile?.id == profile.id && accountProfile?.username == profile.username) {
                    settingsRepository.markAutoCheckInCompleted(checkInAccountId)
                }
            }
            AutoCheckInResult.NO_ACTIVE_EVENT, AutoCheckInResult.FAILED -> Unit
        }
    }

    /**
     * 后台更新扫描。
     *
     * 冷启动与每次回到前台各探一次，真正出不出网由 [AlbumUpdateCenter.isStale] 决定
     * （一轮扫描是"每部漫画一次 /album"，不能随手就打）。
     * 登录之后才把收藏纳进来：未登录时收藏接口拿不到东西。
     */
    LaunchedEffect(
        accountProfile?.id,
        accountSessionRestored,
        foregroundRevision,
        bookshelfRevision,
        albumUpdateCenter,
    ) {
        albumUpdateCenter.scan(
            includeFavorites = accountProfile != null && accountSessionRestored,
            force = false,
        )
    }

    LaunchedEffect(homeRepository, homeRequestId) {
        val previousState = homeState
        val wasRefreshing = isHomeRefreshing
        val previousCategoryId = (previousState as? HomeUiState.Content)
            ?.categories
            ?.getOrNull(homePagerState.currentPage)
            ?.id
        val updatedState = homeRepository.load(preloadCategoryId = previousCategoryId)
        homeState = when {
            wasRefreshing && updatedState is HomeUiState.Error && previousState is HomeUiState.Content -> previousState
            else -> updatedState
        }
        if (updatedState is HomeUiState.Content) {
            val restoredPage = previousCategoryId
                ?.let { id -> updatedState.categories.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
                ?: 0
            if (homePagerState.currentPage != restoredPage) {
                homePagerState.scrollToPage(restoredPage)
            }
        }
        isHomeRefreshing = false
    }

    LaunchedEffect(updateManager) {
        updateManager.checkForUpdates(manual = false, fromStartup = true)
    }

    LaunchedEffect(homeRepository, pendingLoadMoreCategoryId) {
        val categoryId = pendingLoadMoreCategoryId ?: return@LaunchedEffect
        val content = homeState as? HomeUiState.Content
        val category = content?.categories?.firstOrNull { it.id == categoryId }
        if (category == null) {
            pendingLoadMoreCategoryId = null
            return@LaunchedEffect
        }
        val updatedCategory = homeRepository.loadMore(category)
        val latestContent = homeState as? HomeUiState.Content
        pendingLoadMoreCategoryId = null
        if (latestContent != null) {
            homeState = latestContent.copy(
                categories = latestContent.categories.map { current ->
                    if (current.id == categoryId) updatedCategory else current
                },
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface),
    ) {
        // Gemini 风格全站顶栏都是扁平的（批准稿的 .pagehead 就是纯画布色，没有 backdrop-filter），
        // 不需要「内容侧录制 + 栏位采样」这条链路。这里统一关掉：各页的 rememberBarBackdrop()
        // 会一律返回 null，于是 Modifier.layerBackdrop 退化成空操作——那份全屏离屏录制
        // 原本每帧都在跑（内容一滚就要重新光栅化一遍），而且 GEMINI 下没有任何消费者。
        CompositionLocalProvider(
            LocalFlatBars provides (floatingNavBarStyle == FloatingNavBarStyle.GEMINI),
        ) {
        NavDisplay(
            backStack = routeStack,
            modifier = Modifier.fillMaxSize(),
            onBack = ::navigateAccountBack,
            transition = NavTransitions.MiuixDefault,
        ) {
                entry<JmxRoute> { route ->
                    Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface)) {
                    when (route) {
                        JmxRoute.MAIN -> {
                            val navigationBackdrop = rememberBarBackdrop()
                            val showNavigationRail = useNavigationRail()
                            val railState = rememberNavigationRailState(NavigationRailValue.Collapsed)
                            Row(Modifier.fillMaxSize()) {
                            if (showNavigationRail) {
                                NavigationRail(
                                    state = railState,
                                    expandContentDescription = "展开侧边栏",
                                    collapseContentDescription = "收起侧边栏",
                                ) {
                                    tabs.forEachIndexed { index, tab ->
                                        NavigationRailItem(
                                            selected = mainPagerState.selectedPage == index,
                                            onClick = {
                                                searchExpanded = false
                                                mainPagerState.animateToPage(index)
                                            },
                                            icon = tab.icon,
                                            label = tab.label,
                                        )
                                    }
                                }
                            }
                            Scaffold(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .then(
                                    if (showNavigationRail) {
                                        Modifier.consumeWindowInsets(navigationRailStartInsets())
                                    } else {
                                        Modifier
                                    },
                                ),
                            containerColor = Color.Transparent,
                            bottomBar = {
                                if (!showNavigationRail) {
                                if (liquidGlassNavBar) {
                                    if (floatingNavBarStyle == FloatingNavBarStyle.GEMINI) {
                                        GeminiDock(
                                            items = geminiDockItems,
                                            selectedIndex = mainPagerState.selectedPage,
                                            onSelect = { index ->
                                                searchExpanded = false
                                                mainPagerState.animateToPage(index)
                                            },
                                        )
                                    } else if (floatingNavBarStyle == FloatingNavBarStyle.IOS_LIKE) {
                                        IosLiquidGlassNavigationBar(
                                            items = liquidNavigationItems,
                                            selectedIndex = mainPagerState.selectedPage,
                                            onItemClick = { index ->
                                                searchExpanded = false
                                                mainPagerState.animateToPage(index)
                                            },
                                            backdrop = navigationBackdrop,
                                            isBlurActive = navigationBackdrop != null,
                                        )
                                    } else {
                                        BlurredFloatingNavigationBar(backdrop = navigationBackdrop) {
                                            tabs.forEachIndexed { index, tab ->
                                                FloatingNavigationBarItem(
                                                    selected = mainPagerState.selectedPage == index,
                                                    onClick = {
                                                        searchExpanded = false
                                                        mainPagerState.animateToPage(index)
                                                    },
                                                    icon = tab.icon,
                                                    label = tab.label,
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    BlurredBar(
                                        backdrop = navigationBackdrop,
                                        style = TopBarBlurStyle.GAUSSIAN,
                                        modifier = Modifier.background(
                                            if (navigationBackdrop != null) {
                                                Color.Transparent
                                            } else {
                                                MiuixTheme.colorScheme.surface
                                            },
                                        ),
                                    ) {
                                        NavigationBar(
                                            color = if (navigationBackdrop != null) {
                                                Color.Transparent
                                            } else {
                                                MiuixTheme.colorScheme.surface
                                            },
                                        ) {
                                            tabs.forEachIndexed { index, tab ->
                                                NavigationBarItem(
                                                    selected = mainPagerState.selectedPage == index,
                                                    onClick = {
                                                        searchExpanded = false
                                                        mainPagerState.animateToPage(index)
                                                    },
                                                    icon = tab.icon,
                                                    label = tab.label,
                                                )
                                            }
                                        }
                                    }
                                }
                                }
                            },
                        ) { outerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (navigationBackdrop != null) {
                                            Modifier.layerBackdrop(navigationBackdrop)
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                HorizontalPager(
                                    state = mainPagerState.pagerState,
                                    modifier = Modifier.fillMaxSize(),
                                    userScrollEnabled = false,
                                ) { tab ->
                                when (tab) {
                                    0 -> {
                                        // GEMINI 是扁平画布风格（批准稿 design-preview.html 的 .pagehead 就是
                                        // 纯画布色、没有任何 backdrop-filter），顶栏本来不采样内容。
                                        // 传 null 之后 BlurredBar 自己走扁平外观（surface 托底 + 发丝线），
                                        // 这里不必再补底色；其余风格仍创建并使用采样层。
                                        val flatTopBar = floatingNavBarStyle == FloatingNavBarStyle.GEMINI
                                        val pageBackdrop = rememberHomeTopBarBackdrop(flat = flatTopBar)
                                        // 首页的输入（翻页、搜索框）在搜索展开或详情/阅读器在场时一律禁用，
                                        // 这三处原来是同一份长条件抄了三遍，收成一份，免得以后改漏一处。
                                        val homeInputEnabled = !searchExpanded &&
                                            searchSettled &&
                                            detailRequest == null &&
                                            readerRequest == null
                                        // 收起进度跟着首页这一页的生命周期走：切去别的 tab 时页面会被销毁，
                                        // 回到首页从展开态重新开始，不会继承一个"还收着"的状态。
                                        var collapseTarget by remember { mutableFloatStateOf(0f) }
                                        var topBarHeightPx by remember { mutableFloatStateOf(0f) }
                                        // 收起状态机只需要记住"上一次的滚动采样"，没有任何 UI 观察它，
                                        // 所以不放在 Snapshot 状态里：滚动时每帧一次的写入不必产生快照记录与失效检查。
                                        val lastScrollOffset = remember { ScrollOffsetMemory() }
                                        val collapseThresholdPx = with(LocalDensity.current) {
                                            HOME_TOP_BAR_COLLAPSE_THRESHOLD.toPx()
                                        }
                                        // 回调要跨重组保持同一个实例：每次重组都新建一个，HomeScreen 的同名参数就
                                        // 永远不相等（强跳过模式下 lambda 按实例比较），顶栏高度/收起态这类低频变化
                                        // 也会把整棵首页子树连同所有可见封面卡一起拖进重组。
                                        val onHomeScrollOffsetChange: (Float) -> Unit = remember(collapseThresholdPx) {
                                            { offsetPx: Float ->
                                                // 目标态交给纯函数：只有"往下滑且已经离开顶部"才收起，
                                                // 往回滑立刻展开。这里只负责记住这一次采样。
                                                // 还没采过（刚组合、刚换分类页）时只记基准、不判方向：
                                                // 那一帧的偏移属于另一条列表，跟这一次没有可比性。
                                                val previous = lastScrollOffset.value
                                                if (!previous.isNaN()) {
                                                    collapseTarget = homeTopBarCollapseTarget(
                                                        previousOffsetPx = previous,
                                                        currentOffsetPx = offsetPx,
                                                        thresholdPx = collapseThresholdPx,
                                                    )
                                                }
                                                lastScrollOffset.value = offsetPx
                                            }
                                        }
                                        // 换分类页就把基准丢掉：下一页的第一帧会重新建立基准，
                                        // 否则一次横滑之后顶栏可能再也收不起来（基准是上一页的坐标）。
                                        LaunchedEffect(homePagerState.currentPage) {
                                            lastScrollOffset.value = Float.NaN
                                        }
                                        // 顶栏不占 Scaffold 的 topBar 槽，内容区就不知道该给它留多高的头部空间；
                                        // 所以量一次顶栏高度，当作列表的 contentPadding，首屏才不会被顶栏压住。
                                        // 量到之前先按 0 算：这时首页通常还在 Loading，看不到列表，不会闪。
                                        val topBarHeight = with(LocalDensity.current) {
                                            topBarHeightPx.toDp()
                                        }
                                        val collapseProgress by animateFloatAsState(
                                            targetValue = collapseTarget,
                                            animationSpec = tween(
                                                HOME_TOP_BAR_COLLAPSE_DURATION_MILLIS,
                                                easing = HomeTopBarCollapseEasing,
                                            ),
                                            label = "HomeTopBarCollapse",
                                        )
                                        // 顶栏高度量到之后基本不再变，但 PaddingValues 的实例要能跨重组复用：
                                        // 每次重组都新建一个的话（强跳过模式按实例比较参数），HomeScreen 永远不相等。
                                        val homeBottomInset = outerPadding.calculateBottomPadding()
                                        val homeInnerPadding = remember(topBarHeight, homeBottomInset) {
                                            PaddingValues(top = topBarHeight, bottom = homeBottomInset)
                                        }
                                        // 顶栏叠在内容上，而不是交给 Scaffold 分配高度：
                                        // 交给 Scaffold 时"收起"只是顶栏自己走了、位置还占着，上方会留下一条
                                        // 与内容脱开的空白；叠放之后列表始终能滑到状态栏底下，收起时没有空档，
                                        // 也不用逐帧改高度（那会让整个列表跟着重排）。
                                        Box(Modifier.fillMaxSize()) {
                                            HomeScreen(
                                                innerPadding = homeInnerPadding,
                                                backdrop = pageBackdrop,
                                                state = homeState,
                                                isRefreshing = isHomeRefreshing,
                                                pagerState = homePagerState,
                                                pagerEnabled = homeInputEnabled,
                                                liftedAlbumId = detailRequest
                                                    ?.takeIf {
                                                        it.origin == AlbumDetailOrigin.HOME && it.sourceBounds != null
                                                    }
                                                    ?.album
                                                    ?.id,
                                                onScrollOffsetChange = onHomeScrollOffsetChange,
                                                onLoadMore = { categoryId ->
                                                    val content = homeState as? HomeUiState.Content
                                                    val category = content?.categories?.firstOrNull { it.id == categoryId }
                                                    if (
                                                        category != null &&
                                                        !category.isLoadingMore &&
                                                        !category.endReached &&
                                                        !isHomeRefreshing &&
                                                        pendingLoadMoreCategoryId == null
                                                    ) {
                                                        homeState = content.copy(
                                                            categories = content.categories.map { current ->
                                                                if (current.id == categoryId) {
                                                                    current.copy(isLoadingMore = true, loadMoreError = null)
                                                                } else {
                                                                    current
                                                                }
                                                            },
                                                        )
                                                        pendingLoadMoreCategoryId = categoryId
                                                    }
                                                },
                                                onAlbumSelected = { album, sourceBounds ->
                                                    if (detailRequest == null) {
                                                        detailRequest = AlbumDetailTransitionRequest(
                                                            album = album,
                                                            sourceBounds = sourceBounds,
                                                            origin = AlbumDetailOrigin.HOME,
                                                        )
                                                    }
                                                },
                                                onRefresh = {
                                                    if (!isHomeRefreshing && homeState is HomeUiState.Content) {
                                                        pendingLoadMoreCategoryId = null
                                                        isHomeRefreshing = true
                                                        homeRequestId++
                                                    }
                                                },
                                                onRetry = {
                                                    if (homeState !is HomeUiState.Loading) {
                                                        homeState = HomeUiState.Loading
                                                        homeRequestId++
                                                    }
                                                },
                                            )
                                            BlurredBar(
                                                backdrop = pageBackdrop,
                                                style = topBarBlurStyle,
                                                // fillMaxWidth：叠放后不再有 Scaffold 帮它撑满宽度。
                                                // 位移与淡出只作用于顶栏自己，内容区不动——观感是内容从顶栏
                                                // 底下穿过去，而不是顶栏把内容顶走。
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .onSizeChanged { topBarHeightPx = it.height.toFloat() }
                                                    .graphicsLayer {
                                                        translationY = -size.height * collapseProgress
                                                        alpha = 1f - collapseProgress
                                                    },
                                            ) {
                                                androidx.compose.foundation.layout.Column {
                                                    SmallTopAppBar(
                                                        title = "极光漫画",
                                                        // 扁平底由 BlurredBar 的 null 分支铺；标题这一行必须透传透明，
                                                        // 否则会盖一层不透明表面色，和下面那层 0.92 托底之间拉出横向硬边。
                                                        color = if (pageBackdrop != null || flatTopBar) {
                                                            Color.Transparent
                                                        } else {
                                                            MiuixTheme.colorScheme.surface
                                                        },
                                                        // 搜索展开时顶栏要退场：标题、搜索框、标签行各带一份同样的
                                                        // alpha。收起用的 alpha 在外层容器上，两者天然相乘，
                                                        // 不会像叠在同一层那样互相覆盖。
                                                        modifier = Modifier.graphicsLayer {
                                                            alpha = 1f - searchTransitionProgress
                                                        },
                                                        actions = {
                                                            HomeDiscoveryMenu(
                                                                onWeekly = { navigateAccount(JmxRoute.WEEKLY) },
                                                                onRanking = { navigateAccount(JmxRoute.RANKING) },
                                                                enabled = !searchExpanded && searchSettled,
                                                            )
                                                        },
                                                    )
                                                    // 右上角原来那个搜索按钮和这一条重复，删掉按钮换成常驻搜索条：
                                                    // 点整条进搜索页，真正的输入仍由搜索页自己的 SearchBar 承担。
                                                    HomeSearchEntry(
                                                        enabled = homeInputEnabled,
                                                        onClick = {
                                                            pendingSearchQuery = null
                                                            searchExpanded = true
                                                        },
                                                        modifier = Modifier
                                                            .padding(top = 2.dp, bottom = 10.dp)
                                                            .graphicsLayer { alpha = 1f - searchTransitionProgress },
                                                    )
                                                    val homeCategoryTitles = (homeState as? HomeUiState.Content)
                                                        ?.categories
                                                        ?.map { it.title }
                                                        ?: emptyList()
                                                    dev.jmx.client.effect.BlurTabRow(
                                                        tabs = homeCategoryTitles,
                                                        selectedIndex = homePagerState.currentPage,
                                                        onTabSelected = { index ->
                                                            if (homeInputEnabled) {
                                                                coroutineScope.launch { homePagerState.springAnimateToPage(index) }
                                                            }
                                                        },
                                                        // 指示器与标签行滚动跟随分页实时进度，手动滑动时不再滞后。
                                                        selectionProgress = {
                                                            homePagerState.currentPage +
                                                                homePagerState.currentPageOffsetFraction
                                                        },
                                                        modifier = Modifier.graphicsLayer {
                                                            alpha = 1f - searchTransitionProgress
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    1 -> BookshelfScreen(
                                        innerPadding = PaddingValues(
                                            bottom = outerPadding.calculateBottomPadding(),
                                        ),
                                        repository = bookshelfRepository,
                                        detailRepository = detailRepository,
                                        accountDataRepository = accountDataRepository,
                                        homeRepository = homeRepository,
                                        authenticated = accountProfile != null,
                                        onRequireLogin = ::requestLogin,
                                        revision = bookshelfRevision,
                                        liftedAlbumId = detailRequest
                                            ?.takeIf {
                                                it.origin == AlbumDetailOrigin.BOOKSHELF && it.sourceBounds != null
                                            }
                                            ?.album
                                            ?.id,
                                        onAlbumSelected = { album, sourceBounds ->
                                            if (detailRequest == null) {
                                                detailRequest = AlbumDetailTransitionRequest(
                                                    album = album,
                                                    sourceBounds = sourceBounds,
                                                    origin = AlbumDetailOrigin.BOOKSHELF,
                                                )
                                            }
                                        },
                                        onOpenGroupOrder = {
                                            navigateAccount(JmxRoute.GROUP_ORDER)
                                        },
                                        pendingGroupId = pendingBookshelfGroupId,
                                        onPendingGroupConsumed = { pendingBookshelfGroupId = null },
                                        topBarBlurStyle = topBarBlurStyle,
                                        updateRecords = albumUpdateRecords,
                                        scanningUpdates = scanningAlbumUpdates,
                                        onConfirmUpdates = albumUpdateCenter::acknowledgeBookshelf,
                                        onRefresh = {
                                            // 下拉刷新走强制扫描：用户明确要求"现在就看"，
                                            // 不能被最小扫描间隔挡住。
                                            val result = albumUpdateCenter.scan(
                                                includeFavorites = accountProfile != null,
                                                force = true,
                                            )
                                            if (result != null && !result.completed) error("更新检查部分完成，请稍后重试")
                                        },
                                    )
                                    else -> {
                                        val pageBackdrop = rememberBarBackdrop()
                                        Scaffold(
                                        modifier = Modifier.fillMaxSize(),
                                        containerColor = Color.Transparent,
                                        topBar = {
                                            BlurredBar(
                                                backdrop = pageBackdrop,
                                                style = topBarBlurStyle,
                                            ) {
                                                SmallTopAppBar(
                                                    title = "我的",
                                                    color = if (pageBackdrop != null || LocalFlatBars.current) Color.Transparent else MiuixTheme.colorScheme.surface,
                                                    actions = {
                                                        IconButton(onClick = { navigateAccount(JmxRoute.SETTINGS) }) {
                                                            Icon(
                                                                imageVector = MiuixIcons.Settings,
                                                                contentDescription = "设置",
                                                                tint = MiuixTheme.colorScheme.onBackground,
                                                            )
                                                        }
                                                    },
                                                )
                                            }
                                        },
                                    ) { pagePadding ->
                                        AccountScreen(
                                            innerPadding = PaddingValues(
                                                top = pagePadding.calculateTopPadding(),
                                                bottom = outerPadding.calculateBottomPadding(),
                                            ),
                                            backdrop = pageBackdrop,
                                            profile = accountProfile,
                                            imageHost = homeRepository.currentImageHost,
                                            onLoginRequested = ::requestLogin,
                                            onLogout = {
                                                accountRepository.logout()
                                                accountProfile = null
                                                loginFailure = null
                                            },
                                            onFavorites = { openProtectedAccountPage(JmxRoute.FAVORITES) },
                                            onHistory = { openProtectedAccountPage(JmxRoute.HISTORY) },
                                            onDaily = { openProtectedAccountPage(JmxRoute.DAILY) },
                                            onAbout = { navigateAccount(JmxRoute.ABOUT) },
                                            onDownloads = { navigateAccount(JmxRoute.DOWNLOADS) },
                                            // 只数收藏里的更新：仅在书架、没被收藏的漫画不该让收藏冒红点。
                                            // release 下 albumUpdateRecords 恒为空，角标自然不显示。
                                            favoriteUpdateCount = albumUpdateRecords
                                                .let { countPendingFavorites(it, albumFavoriteIds) },
                                        )
                                        }
                                    }
                                    }
                                }
                                    }
                                }
                            }
                        }
                        JmxRoute.DOWNLOADS -> OfflineDownloadsScreen(
                            state = OfflineDownloadsUiState(
                                items = offlineAlbums.map { it.toDownloadUiModel() },
                                loading = !offlineReady,
                                error = offlineError,
                                busy = offlineBusy,
                            ),
                            onBack = ::navigateAccountBack,
                            onRetry = { downloadOperation { offlineManager.retryInitialization() } },
                            onAlbumClick = { album, bounds ->
                                if (detailRequest == null) downloadOperation {
                                    val manifest = offlineManager.readerManifest(album.id)
                                    if (manifest != null) {
                                        detailOfflineManifest = manifest
                                        detailRequest = AlbumDetailTransitionRequest(album, bounds, AlbumDetailOrigin.DOWNLOADS)
                                    }
                                }
                            },
                            onDelete = { ids -> downloadOperation { offlineManager.delete(ids) } },
                            onExport = { exportIds = it },
                            onPause = { id -> downloadOperation { offlineManager.pause(setOf(id)) } },
                            onResume = { id -> downloadOperation { offlineManager.resume(setOf(id)) } },
                            onRetryDownload = { id -> downloadOperation { offlineManager.resume(setOf(id)) } },
                            onRetryDownloads = { ids -> downloadOperation { offlineManager.resume(ids) } },
                            topBarBlurStyle = topBarBlurStyle,
                            liftedAlbumId = detailRequest?.takeIf { it.origin == AlbumDetailOrigin.DOWNLOADS && it.sourceBounds != null }?.album?.id,
                        )
                        JmxRoute.WEEKLY, JmxRoute.RANKING -> DiscoveryScreen(
                            kind = if (route == JmxRoute.WEEKLY) DiscoveryKind.WEEKLY else DiscoveryKind.RANKING,
                            repository = discoveryRepository,
                            onBack = ::navigateAccountBack,
                            onAlbumSelected = { album, bounds ->
                                if (detailRequest == null) detailRequest = AlbumDetailTransitionRequest(album, bounds, AlbumDetailOrigin.DISCOVERY)
                            },
                            liftedAlbumId = detailRequest?.takeIf { it.origin == AlbumDetailOrigin.DISCOVERY && it.sourceBounds != null }?.album?.id,
                            topBarBlurStyle = topBarBlurStyle,
                        )
                        JmxRoute.ABOUT -> AboutScreen(
                            innerPadding = PaddingValues(),
                            onBack = ::navigateAccountBack,
                            onThirdParty = { navigateAccount(JmxRoute.THIRD_PARTY) },
                        )
                        // 分组序列自带顶栏（下拉菜单 + 完成），套不进下面 else 里那个通用顶栏。
                        JmxRoute.GROUP_ORDER -> BookshelfGroupOrderScreen(
                            innerPadding = PaddingValues(),
                            repository = bookshelfRepository,
                            onBack = {
                                // 顺序可能被改过，回书架时让它重新读一遍分组。
                                bookshelfRevision++
                                navigateAccountBack()
                            },
                            onLocateGroup = { groupId ->
                                pendingBookshelfGroupId = groupId
                                bookshelfRevision++
                                navigateAccountBack()
                            },
                            topBarBlurStyle = topBarBlurStyle,
                        )
                        else -> {
                            val pageBackdrop = rememberBarBackdrop()
                            Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = Color.Transparent,
                            topBar = {
                                // Favorites owns its real Scaffold.topBar; this parent is only a popup host.
                                // Its fallback status-bar padding is not inherited by the favorites screen.
                                if (route != JmxRoute.FAVORITES) {
                                BlurredBar(
                                    backdrop = pageBackdrop,
                                    style = topBarBlurStyle,
                                ) {
                                    SmallTopAppBar(
                                        title = if (route == JmxRoute.HISTORY && historyRemoval.selecting) {
                                            "已选择 ${historyRemoval.selectedIds.size} 部"
                                        } else {
                                            route.title
                                        },
                                        color = if (pageBackdrop != null || LocalFlatBars.current) Color.Transparent else MiuixTheme.colorScheme.surface,
                                        navigationIcon = {
                                            IconButton(
                                                onClick = {
                                                    if (route == JmxRoute.HISTORY && historyRemoval.selecting) {
                                                        historyRemoval.cancel()
                                                    } else {
                                                        navigateAccountBack()
                                                    }
                                                },
                                            ) {
                                                Icon(
                                                    imageVector = MiuixIcons.Back,
                                                    contentDescription = "返回",
                                                    tint = MiuixTheme.colorScheme.onBackground,
                                                )
                                            }
                                        },
                                        actions = {
                                            if (route == JmxRoute.HISTORY) HistoryRemovalActions(historyRemoval)
                                        },
                                    )
                                }
                                }
                            },
                        ) { innerPadding ->
                            when (route) {
                                JmxRoute.FAVORITES,
                                JmxRoute.HISTORY,
                                -> AccountCollectionScreen(
                                    innerPadding = if (route == JmxRoute.FAVORITES) PaddingValues() else innerPadding,
                                    backdrop = pageBackdrop,
                                    kind = if (route == JmxRoute.FAVORITES) {
                                        AccountCollectionKind.FAVORITES
                                    } else {
                                        AccountCollectionKind.HISTORY
                                    },
                                    repository = accountDataRepository,
                                    selection = favoriteSelection.takeIf { route == JmxRoute.FAVORITES },
                                    historyRemoval = historyRemoval.takeIf { route == JmxRoute.HISTORY },
                                    topBarBlurStyle = topBarBlurStyle,
                                    sessionRevision = accountSessionRevision,
                                    favoriteOrder = favoriteSortOrder,
                                    favoriteDirection = favoriteSortDirection,
                                    updateRecords = albumUpdateRecords,
                                    liftedAlbumId = detailRequest
                                        ?.takeIf {
                                            it.origin == AlbumDetailOrigin.ACCOUNT && it.sourceBounds != null
                                        }
                                        ?.album
                                        ?.id,
                                    onAlbumSelected = { album, sourceBounds ->
                                        if (detailRequest == null) {
                                            detailRequest = AlbumDetailTransitionRequest(
                                                album = album,
                                                sourceBounds = sourceBounds,
                                                origin = AlbumDetailOrigin.ACCOUNT,
                                            )
                                        }
                                    },
                                    onRequireLogin = {
                                        pendingProtectedPage = route
                                        requestLogin()
                                    },
                                    title = route.title.takeIf { route == JmxRoute.FAVORITES },
                                    onBack = ::navigateAccountBack.takeIf { route == JmxRoute.FAVORITES },
                                    topBarActions = {
                                        if (route == JmxRoute.FAVORITES && !favoriteSelection.selecting) {
                                            FavoriteSortAction(
                                                order = favoriteSortOrder,
                                                direction = favoriteSortDirection,
                                                onExpandedChange = { favoriteSelection.sortMenuExpanded = it },
                                                onOrderSelected = {
                                                    favoriteSortOrder = it
                                                    settingsRepository.setFavoriteSortOrder(it)
                                                },
                                                onDirectionSelected = {
                                                    favoriteSortDirection = it
                                                    settingsRepository.setFavoriteSortDirection(it)
                                                },
                                            )
                                        }
                                    },
                                )
                                JmxRoute.DAILY -> accountProfile?.let {
                                    DailyCheckScreen(
                                        innerPadding = innerPadding,
                                        profile = it,
                                        repository = accountDataRepository,
                                        onRequireLogin = {
                                            pendingProtectedPage = route
                                            requestLogin()
                                        },
                                    )
                                } ?: AccountScreen(
                                    innerPadding = innerPadding,
                                    profile = null,
                                    imageHost = homeRepository.currentImageHost,
                                    onLoginRequested = ::requestLogin,
                                    onLogout = {},
                                    onFavorites = { openProtectedAccountPage(JmxRoute.FAVORITES) },
                                    onHistory = { openProtectedAccountPage(JmxRoute.HISTORY) },
                                    onDaily = { openProtectedAccountPage(JmxRoute.DAILY) },
                                    onAbout = { navigateAccount(JmxRoute.ABOUT) },
                                            onDownloads = { navigateAccount(JmxRoute.DOWNLOADS) },
                                )
                                JmxRoute.THIRD_PARTY -> ThirdPartyListScreen(innerPadding)
                                JmxRoute.SETTINGS -> SettingsScreen(
                                    innerPadding = innerPadding,
                                    backdrop = pageBackdrop,
                                    repository = settingsRepository,
                                    themeMode = themeMode,
                                    onThemeModeChanged = onThemeModeChanged,
                                    autoCheckIn = autoCheckIn,
                                    onAutoCheckInChanged = {
                                        autoCheckIn = it
                                        settingsRepository.setAutoCheckInEnabled(it)
                                    },
                                    autoCheckUpdates = updateState.autoCheckEnabled,
                                    checkingForUpdates = updateState.checking,
                                    currentVersion = updateManager.localVersionName,
                                    onAutoCheckUpdatesChanged = updateManager::setAutoCheckEnabled,
                                    onCheckForUpdates = {
                                        coroutineScope.launch {
                                            updateManager.checkForUpdates(manual = true)
                                        }
                                    },
                                    onImageHostChanged = { homeRequestId++ },
                                    onContentLanguageChanged = {
                                        // 简繁由服务端渲染后返回，已加载的标题/简介/标签不会自行变化，
                                        // 必须像切换图源那样丢弃当前内容重新请求。
                                        homeRequestId++
                                        bookshelfRevision++
                                        accountSessionRevision++
                                    },
                                    onTopBarBlurStyleChanged = { topBarBlurStyle = it },
                                    onLiquidGlassNavBarChanged = { liquidGlassNavBar = it },
                                    onFloatingNavBarStyleChanged = { floatingNavBarStyle = it },
                                    comicUpdateSummary = albumUpdateSummary,
                                    scanningComicUpdates = scanningAlbumUpdates,
                                    onScanComicUpdates = {
                                        coroutineScope.launch {
                                            val result = albumUpdateCenter.scan(
                                                includeFavorites = accountProfile != null,
                                                force = true,
                                            )
                                            if (result != null && !result.completed) error("更新检查部分完成，请稍后重试")
                                        }
                                    },
                                    onSimulateComicUpdates = {
                                        albumUpdateCenter.simulateUpdates(
                                            albums = SIMULATED_UPDATE_ALBUMS,
                                            chapters = SIMULATED_UPDATE_CHAPTERS,
                                        )
                                    },
                                    onClearComicUpdates = albumUpdateCenter::clearAllPending,
                                )
                                JmxRoute.MAIN,
                                JmxRoute.WEEKLY,
                                JmxRoute.RANKING,
                                JmxRoute.ABOUT,
                                JmxRoute.GROUP_ORDER,
                                JmxRoute.DOWNLOADS,
                                -> Unit
                            }
                        }
                        }
                    }
                    }
                }
            }

        searchTransition.AnimatedVisibility(
            visible = { it },
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(5f),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MiuixTheme.colorScheme.surface)
                    .pointerInput(Unit) {
                        // Participate in hit testing over empty search space; do not consume
                        // child gestures, but never let taps reach the fading home controls.
                        awaitPointerEventScope { while (true) awaitPointerEvent() }
                    },
            ) {
                ComicSearchScreen(
                    homeRepository = homeRepository,
                    initialQuery = pendingSearchQuery,
                    transitionProgress = { searchTransitionProgress },
                    manageSystemBar = detailRequest == null && readerRequest == null,
                    liftedAlbumId = detailRequest
                        ?.takeIf {
                            it.origin == AlbumDetailOrigin.SEARCH && it.sourceBounds != null
                        }
                        ?.album
                        ?.id,
                    onDismiss = {
                        searchExpanded = false
                        pendingSearchQuery = null
                    },
                    onAlbumSelected = { album, sourceBounds ->
                        if (detailRequest == null) {
                            detailRequest = AlbumDetailTransitionRequest(
                                album = album,
                                sourceBounds = sourceBounds,
                                origin = AlbumDetailOrigin.SEARCH,
                            )
                        }
                    },
                )
            }
        }

        // 点开就算"看过"：用户要求不必真的阅读。这里先按已知话数清掉提示，
        // 详情加载完还会用更准的章节数再对一次账（onChaptersLoaded）。
        LaunchedEffect(detailRequest?.album?.id) {
            detailRequest?.album?.id?.let { albumUpdateCenter.markSeen(it) }
        }

        // 只有详情页开着的时候才需要这份"离线章节完成度"。后台每下完一页都会发一次新列表，
        // 在根作用域无条件读它，等于用户在前台看书/刷首页时，整个外壳跟着下载进度逐页重组。
        // 写成 `?.let` 之后，detailRequest 为空时根本不会去读那个 State，也就不会订阅。
        val offlineDetailVersion = detailRequest?.album?.id?.let { albumId ->
            offlineAlbums.firstOrNull { it.id == albumId }
                ?.let { item -> item.chapters.map { it.id to it.completed } }
        }
        LaunchedEffect(detailRequest?.album?.id, offlineDetailVersion) {
            val request = detailRequest
            if (request?.origin == AlbumDetailOrigin.DOWNLOADS) {
                detailOfflineManifest = offlineManager.readerManifest(request.album.id)
            }
        }

        detailRequest?.let { request ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(6f),
            ) {
                AlbumDetailTransitionHost(
                    request = request,
                    repository = detailRepository,
                    favoriteRepository = accountDataRepository,
                    sessionRevision = accountSessionRevision,
                    offlineAlbum = if (request.origin == AlbumDetailOrigin.DOWNLOADS) offlineAlbums.firstOrNull { it.id == request.album.id } else null,
                    offlineManifest = if (request.origin == AlbumDetailOrigin.DOWNLOADS) detailOfflineManifest else null,
                    onDownload = ::requestDownload,
                    readerActive = readerRequest != null,
                    authenticated = accountProfile != null,
                    onRequireLogin = ::requestLogin,
                    bookshelfRepository = bookshelfRepository,
                    onBookshelfChanged = { bookshelfRevision++ },
                    onFavoriteChanged = { added ->
                        accountSessionRevision++
                        accountProfile?.let { profile ->
                            val current = profile.currentFavoriteCount ?: 0
                            val maximum = profile.maxFavoriteCount ?: Int.MAX_VALUE
                            val updated = profile.copy(
                                currentFavoriteCount = (current + if (added) 1 else -1)
                                    .coerceIn(0, maximum),
                            )
                            accountProfile = updated
                            accountRepository.update(updated)
                        }
                    },
                    onSearchRequested = { query ->
                        pendingSearchQuery = query
                        while (routeStack.size > 1) routeStack.removeAt(routeStack.lastIndex)
                        mainPagerState.animateToPage(0)
                        searchExpanded = true
                    },
                    onStartReading = { readerRequest = it },
                    onDismiss = { detailRequest = null },
                    onChaptersLoaded = { albumId, chapterCount ->
                        albumUpdateCenter.markSeen(albumId, chapterCount)
                    },
                    topBarBlurStyle = topBarBlurStyle,
                )
            }
        }

        readerRequest?.let { request ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(10f),
            ) {
                ComicReaderScreen(
                    request = request,
                    repository = readerRepository,
                    onProgress = { progress ->
                        if (request.source is ReaderResourceSource.Offline) offlineProgress.save(progress)
                        bookshelfRepository.recordProgress(
                            albumId = progress.album.id,
                            chapterId = progress.chapterId,
                            chapterName = progress.chapterName,
                            pageIndex = progress.pageIndex,
                            pageCount = progress.pageCount,
                        )
                    },
                    onBack = {
                        readerRequest = null
                        bookshelfRevision++
                    },
                )
            }
        }

        DownloadExportDialogs(manager = offlineManager, selectedIds = exportIds, onDismiss = { exportIds = null })

        AccountLoginDialog(
            show = showLogin,
            initialUsername = accountRepository.lastUsername(),
            submitting = loginSubmitting,
            failure = loginFailure,
            onDismiss = {
                if (!loginSubmitting) {
                    showLogin = false
                    loginFailure = null
                }
            },
            onSubmit = { username, password ->
                if (!loginSubmitting) {
                    loginSubmitting = true
                    loginFailure = null
                    coroutineScope.launch {
                        try {
                            when (val result = accountRepository.login(username, password)) {
                                is JmxResult.Success -> {
                                    accountProfile = result.value
                                    accountSessionRevision++
                                    showLogin = false
                                    pendingProtectedPage?.let(::navigateAccount)
                                    pendingProtectedPage = null
                                }
                                is JmxResult.Failure -> {
                                    val userMessage = result.error.toUserMessage()
                                    loginFailure = LoginUiFailure(
                                        title = userMessage.title,
                                        message = "${userMessage.userMessage}\n详细信息：${result.error.toUiMessage()}",
                                    )
                                }
                            }
                        } catch (cancellation: kotlinx.coroutines.CancellationException) {
                            throw cancellation
                        } catch (error: Throwable) {
                            // 兜底：登录路径中任何未被 JmxResult 包裹的异常都在此转为可见的登录错误，
                            // 而非让协程未捕获异常直接使 App 闪退。
                            loginFailure = LoginUiFailure(
                                title = "登录失败",
                                message = error.message ?: "发生未知错误，请稍后重试。",
                            )
                        } finally {
                            loginSubmitting = false
                        }
                    }
                }
            },
        )

        AppUpdateDialog(
            info = updateState.availableUpdate,
            launchingDownload = updateState.launchingDownload,
            onLater = updateManager::dismissUpdate,
            onUpdate = {
                val info = updateState.availableUpdate ?: return@AppUpdateDialog
                coroutineScope.launch {
                    val url = updateManager.resolveDownloadUrl(info)
                    runCatching { uriHandler.openUri(url) }
                        .onSuccess { updateManager.dismissUpdate() }
                        .onFailure { updateManager.reportDownloadLaunchFailure() }
                }
            },
        )
        UpdateResultDialog(
            message = updateState.resultMessage,
            onDismiss = updateManager::dismissResultMessage,
        )
    }
    }
}

@Composable
private fun useNavigationRail(): Boolean {
    val size = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) {
        val width = size.width.toDp()
        val height = size.height.toDp()
        shouldUseNavigationRail(width.value, height.value)
    }
}

/** 侧边栏已经占住窗口起始侧的挖孔和导航条，内容区不要再垫一次。 */
@Composable
private fun navigationRailStartInsets(): WindowInsets =
    WindowInsets.displayCutout.only(WindowInsetsSides.Start)
        .union(WindowInsets.navigationBars.only(WindowInsetsSides.Start))

/**
 * 首页顶栏里的常驻搜索入口。
 *
 * 刻意不做成输入框：点一下整条就进全屏搜索页，真正的输入由搜索页自己的 SearchBar 承担。
 * 顶栏里因此不必再养一份焦点、键盘与输入态，也就不会和搜索页抢光标；
 * 用户看到的还是一个"能搜"的入口，而不是搜索按钮和搜索框两个重复的东西。
 */
@Composable
private fun HomeSearchEntry(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(52.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = MiuixIcons.Basic.Search,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceContainerHigh,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "搜索漫画、作者",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
        }
    }
}

/**
 * 首页顶栏的采样层。
 *
 * GEMINI 是扁平画布风格，顶栏整条不采样内容：创建出来的 [LayerBackdrop] 没有任何 textureBlur
 * 去读它，留着只会让整页内容每帧多录一次离屏层。传 null 之后 [BlurredBar] 自己会走扁平外观
 * （surface 托底 + 底部发丝线），调用方不必再补底色。
 * 其余风格保持原有模糊路径，行为不变。
 */
@Composable
private fun rememberHomeTopBarBackdrop(flat: Boolean): LayerBackdrop? {
    if (flat) return null
    return rememberBarBackdrop()
}

/**
 * 顶栏收起状态机需要的"上一次滚动采样"。
 *
 * 只被滚动回调自己读写，没有任何 UI 观察它，所以刻意不是 Snapshot 状态：
 * 滚动时每帧一次的写入不必产生快照记录与失效检查。
 */
private class ScrollOffsetMemory {
    /**
     * 上一次采样的累积滚动量；[Float.NaN] 表示"还没采过"。
     *
     * 初值和换页后都必须是无值状态：每个分类页有各自的列表，第一帧的偏移可能是几十万，
     * 拿它跟上一次的采样相减会算出一个巨大的正增量，于是横滑切分类时顶栏会自己收起。
     */
    var value: Float = Float.NaN
}

/**
 * 顶栏收起的目标态。
 *
 * 纯函数，只吃两次滚动采样、不碰任何 Compose 状态，所以行为可以被直接断言：
 * - 向下滚，且已经离开顶部超过 [thresholdPx] → 1f（收起）；
 * - 向上滚 → 0f（立即展开：用户往回滑就是想看顶栏，不该还要先滑够一段距离）；
 * - 没动或只挪了不到阈值 → 0f。
 *
 * 两个 offset 都是 [HomeScreen] 上报的累积量（px），不是单帧增量，
 * 因此跨条目、跨次回调都能直接相减来判断方向。
 */
internal fun homeTopBarCollapseTarget(
    previousOffsetPx: Float,
    currentOffsetPx: Float,
    thresholdPx: Float,
): Float {
    val deltaPx = currentOffsetPx - previousOffsetPx
    return if (deltaPx > 0f && currentOffsetPx > thresholdPx) 1f else 0f
}

/**
 * 首页顶栏向下滚超过这个距离才收起；向上滚不受它限制。
 *
 * 原来是 24dp——手指刚动一下就整条收走，观感是"啪"地没了。
 * 现在要真的滑过一段（约等于一栏高度的大半）才触发，收起才有"让位"的意思。
 */
private val HOME_TOP_BAR_COLLAPSE_THRESHOLD = 140.dp

/**
 * 收起动画：460ms + CubicBezier(0.4, 0, 0.2, 1)。
 *
 * 原来 320ms 配 (0.2, 0.8) 是"起手就冲"的快出曲线，收起来太急；
 * 换成起步柔和的曲线并拉长 140ms，才是缩回去而不是弹回去。
 */
private const val HOME_TOP_BAR_COLLAPSE_DURATION_MILLIS = 460
private val HomeTopBarCollapseEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

private data class JmxTab(
    val label: String,
    val icon: ImageVector,
)

private const val ACCOUNT_TAB_INDEX = 2
private val AUTO_CHECK_IN_RETRY_DELAYS_MILLIS = longArrayOf(0L, 15_000L, 45_000L)

/**
 * pop 之后的返回键静默窗口。mIUix 的整屏推拉转场约 500ms，
 * 取 600ms 是为了盖住整个动画：这段时间里的返回一律当作"还在看转场"。
 */
private const val BACK_GUARD_MILLIS = 600L
