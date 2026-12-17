package com.qualcomm_toolbox.specs

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.luminance
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.qualcomm_toolbox.specs.ui.components.AppBackdrop
import com.qualcomm_toolbox.specs.ui.dashboard.DashboardScreen
import com.qualcomm_toolbox.specs.ui.dashboard.DashboardStore
import com.qualcomm_toolbox.specs.ui.screens.AboutContent
import com.qualcomm_toolbox.specs.ui.screens.AppearanceSheet
import com.qualcomm_toolbox.specs.ui.screens.DeviceScreen
import com.qualcomm_toolbox.specs.ui.screens.HardwareScreen
import com.qualcomm_toolbox.specs.ui.screens.MoreScreen
import com.qualcomm_toolbox.specs.ui.screens.PowerScreen
import com.qualcomm_toolbox.specs.ui.screens.ValidateSheet
import com.qualcomm_toolbox.specs.ui.theme.AppearanceStore
import com.qualcomm_toolbox.specs.ui.theme.LocalAppearance
import com.qualcomm_toolbox.specs.ui.theme.SpecsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val store = remember { AppearanceStore(context.applicationContext) }
            val appearance by store.state.collectAsState()
            SpecsTheme(appearance) {
                MainScreen(store)
            }
        }
    }
}

private data class Destination(val title: String, val label: String, val selected: ImageVector, val unselected: ImageVector)

private val destinations = listOf(
    Destination("Specs", "Overview", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    Destination("Hardware", "Hardware", Icons.Rounded.Memory, Icons.Outlined.Memory),
    Destination("Device", "Device", Icons.Rounded.PhoneAndroid, Icons.Outlined.PhoneAndroid),
    Destination("Power & Thermal", "Thermal", Icons.Rounded.Thermostat, Icons.Outlined.Thermostat),
    Destination("More", "More", Icons.Rounded.Apps, Icons.Outlined.Apps),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(store: AppearanceStore, viewModel: MainViewModel = viewModel(), initialTab: Int = 0) {
    var selected by rememberSaveable { mutableIntStateOf(initialTab) }
    var showValidate by rememberSaveable { mutableStateOf(false) }
    var showAppearance by rememberSaveable { mutableStateOf(false) }
    var editingHome by rememberSaveable { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val snackbar = remember { SnackbarHostState() }
    val uploadState by viewModel.uploadState.collectAsState()
    val appearance = LocalAppearance.current
    val appContext = LocalContext.current.applicationContext
    val dashboard = remember { DashboardStore(appContext) }

    LaunchedEffect(uploadState) {
        if (uploadState is UploadState.Success) {
            showValidate = false
            snackbar.showSnackbar((uploadState as UploadState.Success).message)
            viewModel.resetUploadState()
        }
    }

    // Content layer that the liquid glass tab bar samples, blurs and refracts.
    val glassBackdrop = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = Color.Transparent,
            topBar = {
                val barAlpha = appearance.surfaceAlpha * if (appearance.liquidGlass) 0.55f else 0.95f
                LargeTopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(R.drawable.app_icon),
                                contentDescription = null,
                                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(if (selected == 0 && editingHome) "Customise" else destinations[selected].title, fontWeight = FontWeight.Bold)
                        }
                    },
                    actions = {
                        if (selected == 0) {
                            IconButton(onClick = { editingHome = !editingHome }) {
                                Icon(
                                    if (editingHome) Icons.Rounded.Check else Icons.Rounded.Edit,
                                    contentDescription = if (editingHome) "Done" else "Customise home page",
                                    tint = if (editingHome) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                                )
                            }
                        }
                        IconButton(onClick = { showAppearance = true }) {
                            Icon(Icons.Rounded.Palette, contentDescription = "Appearance")
                        }
                        IconButton(onClick = { showValidate = true }) {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = "Validate")
                        }
                        IconButton(onClick = { showAbout = true }) {
                            Icon(Icons.Rounded.Info, contentDescription = "About")
                        }
                    },
                    scrollBehavior = scrollBehavior,
                    colors = TopAppBarDefaults.largeTopAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = barAlpha),
                    ),
                )
            },
            bottomBar = {
                if (!appearance.liquidGlass) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = appearance.surfaceAlpha)) {
                        destinations.forEachIndexed { index, d ->
                            NavigationBarItem(
                                selected = selected == index,
                                onClick = { selected = index; editingHome = false },
                                icon = { Icon(if (selected == index) d.selected else d.unselected, contentDescription = d.label) },
                                label = { Text(d.label, maxLines = 1) },
                            )
                        }
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbar) },
        ) { innerPadding ->
            // Only the top inset: content scrolls behind the (translucent) bottom bar.
            Box(Modifier.fillMaxSize().then(if (appearance.liquidGlass) Modifier.layerBackdrop(glassBackdrop) else Modifier)) {
            AppBackdrop {
            Box(Modifier.padding(top = innerPadding.calculateTopPadding())) {
                AnimatedContent(
                    targetState = selected,
                    transitionSpec = {
                        (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 24 }) togetherWith fadeOut(tween(120))
                    },
                    label = "screen",
                ) { index ->
                    when (index) {
                        0 -> DashboardScreen(viewModel, dashboard, editingHome, onEditingChange = { editingHome = it }, onValidate = { showValidate = true })
                        1 -> HardwareScreen(viewModel)
                        2 -> DeviceScreen(viewModel)
                        3 -> PowerScreen(viewModel)
                        else -> MoreScreen(viewModel)
                    }
                }
            }
            }
            }
        }
        if (appearance.liquidGlass) {
            GlassTabBar(glassBackdrop, selected, Modifier.align(Alignment.BottomCenter)) { selected = it; editingHome = false }
        }
    }

    if (showAppearance) {
        AppearanceSheet(appearance, onChange = store::update, onDismiss = { showAppearance = false })
    }
    if (showValidate) {
        ValidateSheet(viewModel, onDismiss = {
            showValidate = false
            viewModel.resetUploadState()
        })
    }
    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("Close") } },
            icon = { Icon(Icons.Rounded.Info, contentDescription = null) },
            text = { AboutContent() },
        )
    }
}

/**
 * Floating liquid glass tab bar: the content behind it is really sampled, blurred, colour-boosted
 * (vibrancy) and refracted at the rounded edges like a glass lens (Android 13+; blur only on 12,
 * tinted fallback below).
 */
@Composable
private fun GlassTabBar(backdrop: LayerBackdrop, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val pill = RoundedCornerShape(50)
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val tint = if (dark) Color.Black else Color.White
    val tintAlpha = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (dark) 0.22f else 0.35f
        else -> 0.85f // no blur available: keep the bar readable
    }
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(68.dp)
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { pill },
                    effects = {
                        vibrancy()
                        blur(6.dp.toPx())
                        lens(16.dp.toPx(), 28.dp.toPx(), chromaticAberration = true)
                    },
                    onDrawSurface = { drawRect(tint.copy(alpha = tintAlpha)) },
                )
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            destinations.forEachIndexed { index, d ->
                val isSel = index == selected
                val bg by animateColorAsState(
                    if (isSel) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent,
                    label = "tab",
                )
                val fg by animateColorAsState(
                    if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    label = "tabFg",
                )
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(pill)
                        .background(bg)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(if (isSel) d.selected else d.unselected, contentDescription = d.label, tint = fg, modifier = Modifier.size(22.dp))
                    Text(d.label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}
