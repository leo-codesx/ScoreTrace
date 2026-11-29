package com.fenji.scoretrace.ui.navigation

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fenji.scoretrace.R
import com.fenji.scoretrace.ui.component.bottombar.FloatingBottomBar
import com.fenji.scoretrace.ui.component.bottombar.NavigationItem
import com.fenji.scoretrace.ui.music.MusicPlayerViewModel
import com.fenji.scoretrace.ui.screen.ai.AiHistoryScreen
import com.fenji.scoretrace.ui.screen.ai.AiScreen
import com.fenji.scoretrace.ui.screen.auth.LoginScreen
import com.fenji.scoretrace.ui.screen.auth.AuthViewModel
import com.fenji.scoretrace.ui.screen.auth.DataMigrationViewModel
import com.fenji.scoretrace.ui.screen.home.HomeScreen
import com.fenji.scoretrace.ui.screen.mine.AboutScreen
import com.fenji.scoretrace.ui.screen.mine.AccountSettingsScreen
import com.fenji.scoretrace.ui.screen.mine.AiModelSettingsScreen
import com.fenji.scoretrace.ui.screen.mine.FeedbackScreen
import com.fenji.scoretrace.ui.screen.mine.LegalDocumentScreen
import com.fenji.scoretrace.ui.screen.mine.MineScreen
import com.fenji.scoretrace.ui.screen.mine.ThemeSettingsScreen
import com.fenji.scoretrace.ui.screen.notification.NotificationDetailScreen
import com.fenji.scoretrace.ui.screen.notification.NotificationScreen
import com.fenji.scoretrace.ui.screen.school.TargetSchoolScreen
import com.fenji.scoretrace.ui.screen.score.AiScoreInputScreen
import com.fenji.scoretrace.ui.screen.score.ManualScoreInputScreen
import com.fenji.scoretrace.ui.screen.score.ScoreDetailScreen
import com.fenji.scoretrace.ui.screen.score.ScoreScreenNew
import com.fenji.scoretrace.ui.screen.subject.SubjectConfigScreen
import com.fenji.scoretrace.ui.screen.tools.MajorExplorerScreen
import com.fenji.scoretrace.ui.screen.tools.ScoreConvertScreen
import com.fenji.scoretrace.ui.screen.tools.ScoreSectionScreen
import com.fenji.scoretrace.ui.screen.tools.ToolsScreen
import com.fenji.scoretrace.ui.theme.LocalEnableBlur
import com.fenji.scoretrace.ui.theme.LocalEnableLiquidGlass
import com.fenji.scoretrace.ui.theme.LocalEnablePredictiveBack
import com.fenji.scoretrace.util.AppToast
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect

/**
 * 顶层导航。音乐播放器的 ViewModel 在这一层获取——它的 ViewModelStoreOwner 是 Activity，
 * 因此切底部 Tab 不会把它销毁，音乐也就不会被中断。
 *
 * 过渡动画：底部 Tab 之间用淡入淡出（[tabEnter]/[tabExit]），二级页面用视差水平滑动（见下方 NavHost 默认动画）。
 * 轻提示由 [com.fenji.scoretrace.util.AppToast] 全局队列管理，宿主 `AppToastHost` 挂在 MainActivity。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppNavHost(
    navController: NavHostController = rememberNavController(),
    musicViewModel: MusicPlayerViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel(),
    contentReady: Boolean = true,
    onBottomBarVisibleChange: (Boolean) -> Unit = {},
) {
    val enableBlur = LocalEnableBlur.current
    val enableLiquidGlass = LocalEnableLiquidGlass.current
    val enablePredictiveBack = LocalEnablePredictiveBack.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // 强制登录：起始页由「同步读到的登录态」决定（AuthViewModel 初值即同步），
    // 已登录进首页、未登录进登录页；避免已登录用户首帧闪一下登录页。
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val migrationViewModel: DataMigrationViewModel = hiltViewModel()
    val migrationState by migrationViewModel.state.collectAsStateWithLifecycle()
    val startDestination = remember { if (authState.isLoggedIn) Screen.Home.route else Screen.Login.route }
    // 键盘弹出时隐藏底栏，让 AI 输入框紧贴键盘（配合 AiScreen 的 imePadding）
    val imeVisible = WindowInsets.isImeVisible
    // 首页悬浮音乐面板状态提升到此处：点击任意底部 Tab 时一并收起（面板是跨 Tab 的全局浮层）
    var showMusicPanel by rememberSaveable { mutableStateOf(false) }
    // 成绩详情「AI分析本次考试」注入的问题：切到 AI Tab 后由 AiScreen 消费并自动发起对话
    var pendingAiPrompt by rememberSaveable { mutableStateOf<String?>(null) }
    // 全屏页（设计稿无底部导航栏）：成绩详情、目标院校、AI录成绩、通知中心均隐藏底栏
    val hideBottomBar = currentRoute?.startsWith("score_detail") == true ||
        currentRoute == Screen.TargetSchool.route ||
        currentRoute == Screen.AiScoreInput.route ||
        currentRoute?.startsWith("manual_score_input") == true ||
        currentRoute == Screen.Notifications.route ||
        currentRoute?.startsWith("notification_detail") == true ||
        currentRoute == Screen.SubjectConfig.route ||
        currentRoute == Screen.ScoreConvert.route ||
        currentRoute == Screen.ScoreSection.route ||
        currentRoute == Screen.MajorExplorer.route ||
        currentRoute == Screen.ThemeSettings.route ||
        currentRoute == Screen.AiModelSettings.route ||
        currentRoute == Screen.AiHistory.route ||
        currentRoute == Screen.About.route ||
        currentRoute == Screen.Feedback.route ||
        currentRoute == Screen.Login.route ||
        currentRoute == Screen.AccountSettings.route ||
        currentRoute == Screen.PrivacyPolicy.route ||
        currentRoute == Screen.UserAgreement.route ||
        (currentRoute == Screen.AI.route && imeVisible)

    // 悬浮底栏高度 = 64dp Pill + 16dp 悬浮下边距 = 80dp，内容再额外留 20dp 呼吸感，
    // 避免最后一张卡片正好贴在 Pill 上。内容区不扣这段高度，自己延伸到 Pill 后方供 Haze 采样。
    val barBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomContentPadding = if (hideBottomBar) 0.dp else 100.dp + barBottomPadding

    LaunchedEffect(hideBottomBar) { onBottomBarVisibleChange(!hideBottomBar) }

    // 启动海报与登录页必须静默：首页虽然已在启动海报下方组合，但只有 contentReady 后才允许出声。
    LaunchedEffect(contentReady, currentRoute, authState.isLoggedIn) {
        if (!contentReady || !authState.isLoggedIn || currentRoute == Screen.Login.route) {
            musicViewModel.enterSilentSurface()
        }
    }

    // 前后台：退到后台（ON_STOP）立即暂停，回到前台（ON_START）且当前在主页时恢复播放。
    // 其他 Tab 不回前台自动续播——避免在成绩/AI 页被突然响起的声音打断。
    val lifecycleOwner = LocalLifecycleOwner.current
    val onHomeRoute = currentRoute == Screen.Home.route
    DisposableEffect(lifecycleOwner, contentReady, onHomeRoute) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> musicViewModel.onAppBackground()
                Lifecycle.Event.ON_START -> if (contentReady && onHomeRoute) musicViewModel.onAppForeground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 首次登录成功后检测本机未绑定账号的数据，弹窗询问是否迁移。
    LaunchedEffect(authState.isLoggedIn) {
        if (authState.isLoggedIn) migrationViewModel.checkOnce()
    }

    // 登录态运行时切换（登录成功 / 退出登录）：送到对应页面并清空返回栈，防止按返回键退回上一态。
    // 首次组合时 startDestination 已经正确，故跳过第一轮（此时路由可能还没 settle）。
    var guardArmed by remember { mutableStateOf(false) }
    LaunchedEffect(authState.isLoggedIn) {
        if (!guardArmed) {
            guardArmed = true
            return@LaunchedEffect
        }
        val target = if (authState.isLoggedIn) Screen.Home.route else Screen.Login.route
        if (currentRoute != target) {
            navController.navigate(target) {
                popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    val tabs = listOf(
        NavigationItem(Screen.Home.route, R.string.tab_home, rememberVectorPainter(Icons.Filled.Home)),
        NavigationItem(Screen.AI.route, R.string.tab_ai, painterResource(R.drawable.ic_ai_logo)),
        NavigationItem(Screen.Score.route, R.string.tab_score, painterResource(R.drawable.ic_bar_chart)),
        NavigationItem(Screen.Tools.route, R.string.tab_tools, painterResource(R.drawable.ic_auto_awesome)),
        NavigationItem(Screen.Mine.route, R.string.tab_mine, rememberVectorPainter(Icons.Filled.Person)),
    )

    // 返回键：五个底部 Tab 上连按两次退出应用；其余子页面（成绩详情/目标院校/设置等）返回上一页。
    val topLevelRoutes = listOf(
        Screen.Home.route,
        Screen.AI.route,
        Screen.Score.route,
        Screen.Tools.route,
        Screen.Mine.route,
    )
    var lastBackPressTime by remember { mutableLongStateOf(0L) }
    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }
    val context = LocalContext.current
    // 二级页且开关开启时才接管返回；关闭时二级页交回 NavHost 的默认返回逻辑。
    val predictiveBackRoute = enablePredictiveBack && currentRoute != null &&
        currentRoute !in topLevelRoutes && currentRoute != Screen.Login.route
    PredictiveBackHandler(enabled = predictiveBackRoute) { progress ->
        try {
            // 直接驱动页面缩放/淡出，手势中途取消时复位，不留下半透明页面
            progress.collect { predictiveBackProgress = it.progress }
            predictiveBackProgress = 0f
            navController.popBackStack()
        } catch (_: CancellationException) {
            predictiveBackProgress = 0f
        }
    }
    // 底部 Tab 与登录页都没有可返回的上一页 → 连按两次退出应用
    BackHandler(enabled = !predictiveBackRoute && (currentRoute in topLevelRoutes || currentRoute == Screen.Login.route)) {
        val now = System.currentTimeMillis()
        if (now - lastBackPressTime < 2000L) {
            (context as? Activity)?.finish()
        } else {
            lastBackPressTime = now
            AppToast.info("再按一次退出应用")
        }
    }

    val hazeState = rememberHazeState()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            if (!hideBottomBar) {
                FloatingBottomBar(
                    items = tabs,
                    currentRoute = currentRoute,
                    onSelect = {
                        // 切 Tab 前先收起音乐面板
                        showMusicPanel = false
                        navController.navigateToTab(it.route)
                    },
                    hazeState = hazeState,
                    enableBlur = enableBlur,
                    enableLiquidGlass = enableLiquidGlass,
                )
            }
        },
        // 顶部由 Scaffold 处理状态栏；底部不再扣除底栏高度，内容延伸到 Pill 后方供模糊/折射采样
        contentWindowInsets = WindowInsets.statusBars,
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .graphicsLayer {
                    val progress = predictiveBackProgress
                    // 只做位移 + 淡化，不再应用 App 自绘缩放。
                    // 系统预测性返回本身会叠加一层预览缩放，两者相乘会在 ColorOS 上放大成「页面缩小」，
                    // 去掉自绘 scale 后返回动画回归纯净的位移与淡化。
                    translationX = -24.dp.toPx() * progress
                    alpha = 1f - 0.25f * progress
                }
                .then(if (enableBlur) Modifier.hazeSource(hazeState) else Modifier),
            // 进入二级页：新页从右整幅滑入，当前页只向左退 1/3 并淡出（视差，显得更顺滑）
            enterTransition = {
                slideInHorizontally(
                    initialOffsetX = { it },
                    animationSpec = tween(300, easing = FastOutSlowInEasing),
                ) + fadeIn(animationSpec = tween(300))
            },
            exitTransition = {
                slideOutHorizontally(
                    targetOffsetX = { -it / 3 },
                    animationSpec = tween(300, easing = FastOutSlowInEasing),
                ) + fadeOut(animationSpec = tween(300))
            },
            // 返回：上一页从左侧 1/3 处滑回，当前页整幅向右滑出
            popEnterTransition = {
                slideInHorizontally(
                    initialOffsetX = { -it / 3 },
                    animationSpec = tween(300, easing = FastOutSlowInEasing),
                ) + fadeIn(animationSpec = tween(300))
            },
            popExitTransition = {
                slideOutHorizontally(
                    targetOffsetX = { it },
                    animationSpec = tween(300, easing = FastOutSlowInEasing),
                ) + fadeOut(animationSpec = tween(300))
            },
        ) {
            // 四个底部 Tab 用淡入淡出，避免水平滑动在平级切换时的突兀感
            composable(
                route = Screen.Home.route,
                enterTransition = { tabEnter() },
                exitTransition = { tabExit() },
                popEnterTransition = { tabEnter() },
                popExitTransition = { tabExit() },
            ) {
                HomeScreen(
                    musicViewModel = musicViewModel,
                    contentReady = contentReady,
                    showMusicPanel = showMusicPanel,
                    onMusicPanelChange = { showMusicPanel = it },
                    bottomContentPadding = bottomContentPadding,
                    onOpenScore = { navController.navigateToTab(Screen.Score.route) },
                    onOpenTargetSchool = { navController.navigate(Screen.TargetSchool.route) },
                    onOpenAiScore = { navController.navigate(Screen.AiScoreInput.createRoute()) },
                    onOpenManualScore = { navController.navigate(Screen.ManualScoreInput.createRoute()) },
                    onOpenNotification = { navController.navigate(Screen.Notifications.route) },
                )
            }
            composable(
                route = Screen.AI.route,
                enterTransition = { tabEnter() },
                exitTransition = { tabExit() },
                popEnterTransition = { tabEnter() },
                popExitTransition = { tabExit() },
            ) { entry ->
                val loadConversationId by entry.savedStateHandle
                    .getStateFlow(KEY_LOAD_CONVERSATION, -1L)
                    .collectAsStateWithLifecycle()
                val newChatTick by entry.savedStateHandle
                    .getStateFlow(KEY_NEW_CHAT, 0L)
                    .collectAsStateWithLifecycle()
                AiScreen(
                    bottomPadding = if (hideBottomBar) 0.dp else bottomContentPadding,
                    onOpenHistory = { navController.navigate(Screen.AiHistory.route) },
                    onOpenAiScore = { pickImage ->
                        navController.navigate(Screen.AiScoreInput.createRoute(pickImage))
                    },
                    onOpenAiModelSettings = { navController.navigate(Screen.AiModelSettings.route) },
                    loadConversationId = loadConversationId,
                    newChatTick = newChatTick,
                    onCommandConsumed = {
                        entry.savedStateHandle[KEY_LOAD_CONVERSATION] = -1L
                        entry.savedStateHandle[KEY_NEW_CHAT] = 0L
                    },
                    pendingPrompt = pendingAiPrompt,
                    onPromptConsumed = { pendingAiPrompt = null },
                )
            }
            composable(
                route = Screen.Score.route,
                enterTransition = { tabEnter() },
                exitTransition = { tabExit() },
                popEnterTransition = { tabEnter() },
                popExitTransition = { tabExit() },
            ) {
                ScoreScreenNew(
                    bottomContentPadding = bottomContentPadding,
                    onOpenAi = { navController.navigateToTab(Screen.AI.route) },
                    onOpenDetail = { examId ->
                        navController.navigate(Screen.ScoreDetail.createRoute(examId))
                    },
                )
            }
            composable(
                route = Screen.Tools.route,
                enterTransition = { tabEnter() },
                exitTransition = { tabExit() },
                popEnterTransition = { tabEnter() },
                popExitTransition = { tabExit() },
            ) {
                ToolsScreen(
                    bottomContentPadding = bottomContentPadding,
                    onOpenScoreConvert = { navController.navigate(Screen.ScoreConvert.route) },
                    onOpenScoreSection = { navController.navigate(Screen.ScoreSection.route) },
                    onOpenMajorExplorer = { navController.navigate(Screen.MajorExplorer.route) },
                )
            }
            composable(
                route = Screen.ScoreDetail.ROUTE,
                arguments = listOf(
                    navArgument(Screen.ScoreDetail.ARG_EXAM_ID) { type = NavType.LongType },
                ),
            ) { entry ->
                ScoreDetailScreen(
                    examId = entry.arguments?.getLong(Screen.ScoreDetail.ARG_EXAM_ID) ?: 0L,
                    onBack = { navController.popBackStack() },
                    onAiAnalyze = { prompt ->
                        pendingAiPrompt = prompt
                        navController.navigateToTab(Screen.AI.route)
                    },
                    onEdit = { examId ->
                        navController.navigate(Screen.ManualScoreInput.createRoute(examId))
                    },
                )
            }
            composable(
                route = Screen.Mine.route,
                enterTransition = { tabEnter() },
                exitTransition = { tabExit() },
                popEnterTransition = { tabEnter() },
                popExitTransition = { tabExit() },
            ) {
                MineScreen(
                    bottomContentPadding = bottomContentPadding,
                    onOpenTargetSchool = { navController.navigate(Screen.TargetSchool.route) },
                    onOpenSubjectConfig = { navController.navigate(Screen.SubjectConfig.route) },
                    onOpenAbout = { navController.navigate(Screen.About.route) },
                    onOpenFeedback = { navController.navigate(Screen.Feedback.route) },
                    onOpenAccountSettings = { navController.navigate(Screen.AccountSettings.route) },
                    onOpenThemeSettings = { navController.navigate(Screen.ThemeSettings.route) },
                    onOpenAiModelSettings = { navController.navigate(Screen.AiModelSettings.route) },
                    onNavigateHome = { navController.navigateToTab(Screen.Home.route) },
                )
            }
            composable(Screen.TargetSchool.route) {
                TargetSchoolScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                )
            }
            composable(
                route = Screen.AiScoreInput.route,
                arguments = listOf(
                    navArgument(Screen.AiScoreInput.ARG_AUTO_PICK) {
                        type = NavType.BoolType
                        defaultValue = false
                    },
                ),
            ) { entry ->
                AiScoreInputScreen(
                    autoPickImage = entry.arguments?.getBoolean(Screen.AiScoreInput.ARG_AUTO_PICK) ?: false,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                    onOpenAiModelSettings = { navController.navigate(Screen.AiModelSettings.route) },
                )
            }
            composable(
                route = Screen.ManualScoreInput.route,
                arguments = listOf(
                    navArgument(Screen.ManualScoreInput.ARG_EXAM_ID) {
                        type = NavType.LongType
                        defaultValue = Screen.ManualScoreInput.NO_EXAM_ID
                    },
                ),
            ) {
                ManualScoreInputScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                )
            }
            composable(Screen.Notifications.route) {
                NotificationScreen(
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { id ->
                        navController.navigate(Screen.NotificationDetail.createRoute(id))
                    },
                )
            }
            composable(
                route = Screen.NotificationDetail.route,
                arguments = listOf(
                    navArgument(Screen.NotificationDetail.ARG_ID) { type = NavType.LongType },
                ),
            ) {
                NotificationDetailScreen(onBack = { navController.popBackStack() })
            }
            composable(Screen.ScoreConvert.route) {
                ScoreConvertScreen(onBack = { navController.popBackStack() })
            }
            composable(Screen.ScoreSection.route) {
                ScoreSectionScreen(onBack = { navController.popBackStack() })
            }
            composable(Screen.MajorExplorer.route) {
                MajorExplorerScreen(onBack = { navController.popBackStack() })
            }
            composable(Screen.ThemeSettings.route) {
                ThemeSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(Screen.AiModelSettings.route) {
                AiModelSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(Screen.AiHistory.route) {
                AiHistoryScreen(
                    onBack = { navController.popBackStack() },
                    onOpenConversation = { id ->
                        navController.previousBackStackEntry
                            ?.savedStateHandle?.set(KEY_LOAD_CONVERSATION, id)
                        navController.popBackStack()
                    },
                    onNewChat = {
                        navController.previousBackStackEntry
                            ?.savedStateHandle?.set(KEY_NEW_CHAT, System.currentTimeMillis())
                        navController.popBackStack()
                    },
                )
            }
            composable(Screen.SubjectConfig.route) {
                SubjectConfigScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                )
            }
            composable(Screen.About.route) {
                AboutScreen(
                    onBack = { navController.popBackStack() },
                    onOpenPrivacy = { navController.navigate(Screen.PrivacyPolicy.route) },
                    onOpenAgreement = { navController.navigate(Screen.UserAgreement.route) },
                )
            }
            composable(Screen.PrivacyPolicy.route) {
                LegalDocumentScreen(
                    title = "隐私政策",
                    assetName = "privacy.md",
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Screen.UserAgreement.route) {
                LegalDocumentScreen(
                    title = "用户协议",
                    assetName = "agreement.md",
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Screen.Feedback.route) {
                FeedbackScreen(onBack = { navController.popBackStack() })
            }
            composable(Screen.Login.route) {
                LoginScreen(
                    // 未登录时登录页是唯一页，没有可返回的上一页 → 再按一次退出应用
                    onBack = { if (!navController.popBackStack()) (context as? Activity)?.finish() },
                    onOpenPrivacy = { navController.navigate(Screen.PrivacyPolicy.route) },
                    onOpenAgreement = { navController.navigate(Screen.UserAgreement.route) },
                )
            }
            composable(Screen.AccountSettings.route) {
                // 退出/注销后的跳转由上面的登录守卫统一处理（清栈回登录页）
                AccountSettingsScreen(onBack = { navController.popBackStack() })
            }
        }
    }

    if (migrationState.visible) {
        val data = migrationState.data
        AlertDialog(
            onDismissRequest = { migrationViewModel.dismiss() },
            title = { Text("迁移本地数据？") },
            text = {
                Text(
                    "检测到本机有 ${data.scoreRecords} 条成绩、${data.targetSchools} 个学习目标" +
                        "不属于当前账号（旧账号或未绑定）。是否绑定到当前账号？" +
                        "不绑定只是不展示，不会删除任何数据。",
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !migrationState.claiming,
                    onClick = { migrationViewModel.migrate() },
                ) { Text("迁移") }
            },
            dismissButton = {
                TextButton(onClick = { migrationViewModel.dismiss() }) { Text("暂不迁移") }            },
        )
    }
}

private const val KEY_LOAD_CONVERSATION = "loadConversationId"
private const val KEY_NEW_CHAT = "newChatTick"

/** 底部 Tab 统一的切换逻辑：单栈、保留各 Tab 的滚动位置。 */
private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Tab 进入：淡入 200ms（无位移，符合平级切换直觉）。 */
private fun tabEnter(): EnterTransition = fadeIn(animationSpec = tween(200))

/** Tab 退出：淡出 200ms。 */
private fun tabExit(): ExitTransition = fadeOut(animationSpec = tween(200))


