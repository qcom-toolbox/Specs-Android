package com.qualcomm_toolbox.specs

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qualcomm_toolbox.specs.ui.screens.AboutContent
import com.qualcomm_toolbox.specs.ui.screens.DeviceScreen
import com.qualcomm_toolbox.specs.ui.screens.HardwareScreen
import com.qualcomm_toolbox.specs.ui.screens.OverviewScreen
import com.qualcomm_toolbox.specs.ui.screens.PowerScreen
import com.qualcomm_toolbox.specs.ui.screens.SensorsScreen
import com.qualcomm_toolbox.specs.ui.screens.ValidateSheet
import com.qualcomm_toolbox.specs.ui.theme.SpecsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SpecsTheme {
                MainScreen()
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
    Destination("Sensors", "Sensors", Icons.Rounded.Sensors, Icons.Outlined.Sensors),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel = viewModel()) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var showValidate by rememberSaveable { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val snackbar = remember { SnackbarHostState() }
    val uploadState by viewModel.uploadState.collectAsState()

    LaunchedEffect(uploadState) {
        if (uploadState is UploadState.Success) {
            showValidate = false
            snackbar.showSnackbar((uploadState as UploadState.Success).message)
            viewModel.resetUploadState()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.app_icon),
                            contentDescription = null,
                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(destinations[selected].title, fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    IconButton(onClick = { showValidate = true }) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = "Validate")
                    }
                    IconButton(onClick = { showAbout = true }) {
                        Icon(Icons.Rounded.Info, contentDescription = "About")
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        bottomBar = {
            NavigationBar {
                destinations.forEachIndexed { index, d ->
                    NavigationBarItem(
                        selected = selected == index,
                        onClick = { selected = index },
                        icon = { Icon(if (selected == index) d.selected else d.unselected, contentDescription = d.label) },
                        label = { Text(d.label, maxLines = 1) },
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { innerPadding ->
        Box(Modifier.padding(innerPadding)) {
            AnimatedContent(
                targetState = selected,
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 24 }) togetherWith fadeOut(tween(120))
                },
                label = "screen",
            ) { index ->
                when (index) {
                    0 -> OverviewScreen(viewModel, onValidate = { showValidate = true })
                    1 -> HardwareScreen(viewModel)
                    2 -> DeviceScreen(viewModel)
                    3 -> PowerScreen(viewModel)
                    else -> SensorsScreen(viewModel)
                }
            }
        }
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
