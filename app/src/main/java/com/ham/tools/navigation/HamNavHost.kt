package com.ham.tools.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.ham.tools.AuthUiState
import com.ham.tools.data.qsl.QslNoticeController
import com.ham.tools.data.qsl.QslNotifier
import com.ham.tools.data.qsl.QslSyncScheduler
import com.ham.tools.data.logbook.QsoRecord
import com.ham.tools.data.remote.UserSession
import com.ham.tools.data.tools.ToolIds
import com.ham.tools.data.tools.ToolRegistry
import com.ham.tools.ui.about.AcknowledgementsScreen
import com.ham.tools.ui.about.AuthorScreen
import com.ham.tools.ui.auth.LoginScreen
import com.ham.tools.ui.calc.AntennaLengthScreen
import com.ham.tools.ui.calc.AprsPasscodeScreen
import com.ham.tools.ui.calc.FeedlineLossScreen
import com.ham.tools.ui.calc.LinkBudgetScreen
import com.ham.tools.ui.calc.VswrScreen
import com.ham.tools.ui.calc.WavelengthScreen
import com.ham.tools.ui.audio.CwKeyerScreen
import com.ham.tools.ui.audio.CwTrainerScreen
import com.ham.tools.ui.audio.DtmfScreen
import com.ham.tools.ui.audio.Ft8Screen
import com.ham.tools.ui.audio.SstvScreen
import com.ham.tools.ui.audio.ToneGeneratorScreen
import com.ham.tools.ui.logbook.LogbookScreen
import com.ham.tools.ui.network.CallsignLookupScreen
import com.ham.tools.ui.network.DxClusterScreen
import com.ham.tools.ui.network.GridSquareScreen
import com.ham.tools.ui.network.PropagationScreen
import com.ham.tools.ui.pager.TOP_LEVEL_PAGE_COUNT
import com.ham.tools.ui.pager.TopLevelPager
import com.ham.tools.ui.reference.BandPlanScreen
import com.ham.tools.ui.reference.DmrIdScreen
import com.ham.tools.ui.reference.MorseScreen
import com.ham.tools.ui.reference.PrefixScreen
import com.ham.tools.ui.reference.QCodeScreen
import com.ham.tools.ui.reference.SatRepeaterScreen
import com.ham.tools.ui.settings.SettingsScreen
import com.ham.tools.ui.theme.M3Variant
import com.ham.tools.ui.theme.ThemeMode
import com.ham.tools.ui.tool.ToolPlaceholderScreen
import kotlinx.coroutines.delay

/** 详情页：从右侧推入，返回时推回右侧。 */
private const val QSL_POLL_INTERVAL_MS = 30_000L
private val detailEnter = fadeIn(tween(240)) + slideInHorizontally(tween(280)) { it / 5 }
private val detailExit = fadeOut(tween(160))
private val detailPopEnter = fadeIn(tween(220))
private val detailPopExit = fadeOut(tween(240)) + slideOutHorizontally(tween(260)) { it / 5 }

@Composable
fun HamNavHost(
    navController: NavHostController,
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    accentSeed: Int,
    accentVariant: M3Variant,
    languageCode: String,
    effectiveLanguageCode: String = "zh_cn",
    onLanguageChange: (String) -> Unit,
    session: UserSession?,
    authState: AuthUiState,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onAccentChange: (Int, M3Variant) -> Unit,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit,
    onLogout: () -> Unit,
    onClearAuthError: () -> Unit,
    onReplayOnboarding: () -> Unit = {},
    openQsl: Boolean = false,
    onOpenQslConsumed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val navigator = remember(navController) { SafeNavigator(navController) }
    // 提升到 NavHost 之外：从首页进工具详情再返回时，仍停在原来那一页
    val pagerState = rememberPagerState(pageCount = { TOP_LEVEL_PAGE_COUNT })
    val context = LocalContext.current
    var qslBadge by remember { mutableIntStateOf(0) }
    // 从日志详情发起 QSL：置位后由 TopLevelPager 负责切到 QSL 页，消费后复位
    var logQslRequest by remember { mutableStateOf(false) }
    var qslPrefill by remember { mutableStateOf<QsoRecord?>(null) }

    // 前台 30 秒轮询 + 后台 15 分钟周期任务：发现新的交换申请就发本地通知并更新 Dock 角标。
    // 服务端未部署 QSL 接口（演示模式）时 check() 返回 null，不会发通知也不会显示角标。
    LaunchedEffect(session?.token) {
        val token = session?.token
        if (token.isNullOrBlank()) {
            qslBadge = 0
            QslSyncScheduler.disable(context)
            return@LaunchedEffect
        }
        QslNotifier.ensureChannel(context)
        QslSyncScheduler.enable(context)
        while (true) {
            val summary = QslNoticeController.check(context, token)
            qslBadge = summary?.incoming ?: 0
            delay(QSL_POLL_INTERVAL_MS)
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = modifier
    ) {
        composable(
            route = Routes.HOME,
            enterTransition = { detailPopEnter },
            exitTransition = { detailExit },
            popEnterTransition = { detailPopEnter },
            popExitTransition = { detailPopExit }
        ) {
            TopLevelPager(
                pagerState = pagerState,
                session = session,
                onToolClick = { toolId -> navigator.navigate(Routes.tool(toolId)) },
                onSettingsClick = { navigator.navigate(Routes.SETTINGS) },
                onAuthorClick = { navigator.navigate(Routes.AUTHOR) },
                onAcknowledgementsClick = { navigator.navigate(Routes.ACKNOWLEDGEMENTS) },
                onReplayOnboarding = onReplayOnboarding,
                onLoginClick = { navigator.navigate(Routes.LOGIN) },
                onLogout = onLogout,
                openQsl = openQsl || logQslRequest,
                onOpenQslConsumed = {
                    if (logQslRequest) logQslRequest = false
                    onOpenQslConsumed()
                },
                qslBadge = qslBadge,
                qslPrefill = qslPrefill,
                onQslPrefillConsumed = { qslPrefill = null },
                effectiveLanguageCode = effectiveLanguageCode
            )
        }

        composable(
            route = Routes.SETTINGS,
            enterTransition = { detailEnter },
            exitTransition = { detailExit },
            popEnterTransition = { detailPopEnter },
            popExitTransition = { detailPopExit }
        ) {
            SettingsScreen(
                themeMode = themeMode,
                dynamicColor = dynamicColor,
                accentSeed = accentSeed,
                accentVariant = accentVariant,
                languageCode = languageCode,
                onLanguageChange = onLanguageChange,
                onThemeModeChange = onThemeModeChange,
                onDynamicColorChange = onDynamicColorChange,
                onAccentChange = onAccentChange,
                onBack = { navigator.back() }
            )
        }

        composable(
            route = Routes.AUTHOR,
            enterTransition = { detailEnter },
            exitTransition = { detailExit },
            popEnterTransition = { detailPopEnter },
            popExitTransition = { detailPopExit }
        ) {
            AuthorScreen(onBack = { navigator.back() })
        }

        composable(
            route = Routes.ACKNOWLEDGEMENTS,
            enterTransition = { detailEnter },
            exitTransition = { detailExit },
            popEnterTransition = { detailPopEnter },
            popExitTransition = { detailPopExit }
        ) {
            AcknowledgementsScreen(onBack = { navigator.back() })
        }

        composable(
            route = Routes.LOGIN,
            enterTransition = { detailEnter },
            exitTransition = { detailExit },
            popEnterTransition = { detailPopEnter },
            popExitTransition = { detailPopExit }
        ) {
            LoginScreen(
                uiState = authState,
                session = session,
                onLogin = onLogin,
                onRegister = onRegister,
                onClearError = onClearAuthError,
                onLoggedIn = { navigator.back() },
                onBack = { navigator.back() }
            )
        }

        composable(
            route = Routes.TOOL,
            arguments = listOf(navArgument(Routes.ARG_TOOL_ID) { type = NavType.StringType }),
            enterTransition = { detailEnter },
            exitTransition = { detailExit },
            popEnterTransition = { detailPopEnter },
            popExitTransition = { detailPopExit }
        ) { backStackEntry ->
            val toolId = backStackEntry.arguments?.getString(Routes.ARG_TOOL_ID)
            val tool = ToolRegistry.find(toolId)
            val onBack: () -> Unit = { navigator.back() }

            when (tool?.id) {
                ToolIds.WAVELENGTH -> WavelengthScreen(onBack = onBack)
                ToolIds.ANTENNA_LENGTH -> AntennaLengthScreen(onBack = onBack)
                ToolIds.VSWR -> VswrScreen(onBack = onBack)
                ToolIds.FEEDLINE_LOSS -> FeedlineLossScreen(onBack = onBack)
                ToolIds.LINK_BUDGET -> LinkBudgetScreen(onBack = onBack)
                ToolIds.APRS_PASSCODE -> AprsPasscodeScreen(onBack = onBack)

                ToolIds.BAND_PLAN -> BandPlanScreen(onBack = onBack)
                ToolIds.CALLSIGN_PREFIX -> PrefixScreen(onBack = onBack)
                ToolIds.QCODE -> QCodeScreen(onBack = onBack)
                ToolIds.MORSE_CODE -> MorseScreen(onBack = onBack)
                ToolIds.SAT_REPEATER -> SatRepeaterScreen(onBack = onBack)
                ToolIds.DMR_ID -> DmrIdScreen(onBack = onBack)

                ToolIds.CW_KEYER -> CwKeyerScreen(onBack = onBack)
                ToolIds.CW_TRAINER -> CwTrainerScreen(onBack = onBack)
                ToolIds.DTMF -> DtmfScreen(onBack = onBack)
                ToolIds.TONE_GENERATOR -> ToneGeneratorScreen(onBack = onBack)
                ToolIds.SSTV -> SstvScreen(onBack = onBack)
                ToolIds.FT8 -> Ft8Screen(onBack = onBack)
                ToolIds.PROPAGATION -> PropagationScreen(onBack = onBack)
                ToolIds.DX_CLUSTER -> DxClusterScreen(onBack = onBack)
                ToolIds.GRID_SQUARE -> GridSquareScreen(onBack = onBack)
                ToolIds.CALLSIGN_LOOKUP -> CallsignLookupScreen(onBack = onBack)
                ToolIds.LOG_BOOK -> LogbookScreen(
                    onBack = onBack,
                    session = session,
                    onOpenQsl = { record ->
                        qslPrefill = record
                        logQslRequest = true
                        navigator.back()
                    }
                )

                else -> ToolPlaceholderScreen(
                    toolName = tool?.let { androidx.compose.ui.res.stringResource(it.nameRes) },
                    toolDescription = tool?.let { androidx.compose.ui.res.stringResource(it.descriptionRes) },
                    onBack = onBack
                )
            }
        }
    }
}
