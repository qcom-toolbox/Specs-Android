package com.qualcomm_toolbox.specs

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.qualcomm_toolbox.specs.data.BatterySnapshot
import com.qualcomm_toolbox.specs.data.CameraInfo
import com.qualcomm_toolbox.specs.data.CodecSupport
import com.qualcomm_toolbox.specs.data.MoreInfoProvider
import com.qualcomm_toolbox.specs.data.CoreFrequency
import com.qualcomm_toolbox.specs.data.HardwareProvider
import com.qualcomm_toolbox.specs.data.MemoryUsage
import com.qualcomm_toolbox.specs.data.SensorItem
import com.qualcomm_toolbox.specs.data.SpecsUpload
import com.qualcomm_toolbox.specs.data.ThermalReading
import com.qualcomm_toolbox.specs.data.ThermalStress
import com.qualcomm_toolbox.specs.data.VendorOs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface UploadState {
    data object Idle : UploadState
    data object Working : UploadState
    data class Success(val message: String) : UploadState
    data class Error(val message: String) : UploadState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val hardwareProvider = HardwareProvider(application)
    private val more = MoreInfoProvider(application)
    private val uploader = SpecsUpload(application, hardwareProvider)
    private val prefs = application.getSharedPreferences("upload", Context.MODE_PRIVATE)

    private val _cpuInfo = MutableStateFlow<Map<String, String>>(emptyMap())
    val cpuInfo: StateFlow<Map<String, String>> = _cpuInfo.asStateFlow()

    private val _cores = MutableStateFlow<List<CoreFrequency>>(emptyList())
    val cores: StateFlow<List<CoreFrequency>> = _cores.asStateFlow()

    private val _gpuInfo = MutableStateFlow<Map<String, String>>(emptyMap())
    val gpuInfo: StateFlow<Map<String, String>> = _gpuInfo.asStateFlow()

    private val _deviceInfo = MutableStateFlow<Map<String, String>>(emptyMap())
    val deviceInfo: StateFlow<Map<String, String>> = _deviceInfo.asStateFlow()

    private val _systemInfo = MutableStateFlow<Map<String, String>>(emptyMap())
    val systemInfo: StateFlow<Map<String, String>> = _systemInfo.asStateFlow()

    private val _batteryInfo = MutableStateFlow<Map<String, String>>(emptyMap())
    val batteryInfo: StateFlow<Map<String, String>> = _batteryInfo.asStateFlow()

    private val _battery = MutableStateFlow<BatterySnapshot?>(null)
    val battery: StateFlow<BatterySnapshot?> = _battery.asStateFlow()

    private val _thermal = MutableStateFlow<List<ThermalReading>>(emptyList())
    val thermal: StateFlow<List<ThermalReading>> = _thermal.asStateFlow()

    private val _thermalStress = MutableStateFlow(ThermalStress(null, null, null, 10, null))
    val thermalStress: StateFlow<ThermalStress> = _thermalStress.asStateFlow()

    private val _thermalStatus = MutableStateFlow<String?>(null)
    val thermalStatus: StateFlow<String?> = _thermalStatus.asStateFlow()

    private val _sensors = MutableStateFlow<List<SensorItem>>(emptyList())
    val sensors: StateFlow<List<SensorItem>> = _sensors.asStateFlow()

    private val _ram = MutableStateFlow(MemoryUsage(0, 0))
    val ram: StateFlow<MemoryUsage> = _ram.asStateFlow()

    private val _storage = MutableStateFlow(MemoryUsage(0, 0))
    val storage: StateFlow<MemoryUsage> = _storage.asStateFlow()

    private fun mapFlow() = MutableStateFlow<Map<String, String>>(emptyMap())

    val cpuDetails = mapFlow()
    val memoryDetails = mapFlow()
    val storageDetails = mapFlow()
    val displayInfo = mapFlow()
    val connectivity = mapFlow()
    val features = mapFlow()
    val drm = mapFlow()
    val systemExtras = mapFlow()

    private val _cameras = MutableStateFlow<List<CameraInfo>>(emptyList())
    val cameras: StateFlow<List<CameraInfo>> = _cameras.asStateFlow()

    private val _codecs = MutableStateFlow<List<CodecSupport>>(emptyList())
    val codecs: StateFlow<List<CodecSupport>> = _codecs.asStateFlow()

    /** Manufacturer skin (One UI, Nothing OS, HyperOS…), detected once. */
    val vendorOs: VendorOs = runCatching { VendorOs.detect() }.getOrDefault(VendorOs("Android", null))

    private val _uploadState = MutableStateFlow<UploadState>(UploadState.Idle)
    val uploadState: StateFlow<UploadState> = _uploadState.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            safe { _gpuInfo.value = hardwareProvider.getGpuInfo() }
            safe { _deviceInfo.value = hardwareProvider.getDeviceInfo() }
            safe { _systemInfo.value = linkedMapOf("Vendor OS" to vendorOs.display) + hardwareProvider.getSystemInfo() }
            safe { _sensors.value = hardwareProvider.getSensors() }
            safe { _storage.value = hardwareProvider.getStorageUsage() }
            safe { cpuDetails.value = more.getCpuDetails() }
            safe { storageDetails.value = more.getStorageDetails() }
            safe { displayInfo.value = more.getDisplayInfo() }
            safe { features.value = more.getFeatures() }
            safe { _cameras.value = more.getCameras() }
            safe { _codecs.value = more.getCodecs() }
            safe { drm.value = more.getDrmInfo() }
            val designCapacity = runCatching { more.getBatteryDesignCapacity() }.getOrNull()
            var tick = 0
            while (true) {
                safe { _cpuInfo.value = hardwareProvider.getCpuInfo() }
                safe { _cores.value = hardwareProvider.getCoreFrequencies() }
                safe { _batteryInfo.value = hardwareProvider.getBatteryInfo().let { info ->
                    if (designCapacity == null) info else LinkedHashMap(info).apply { put("Design Capacity", designCapacity) }
                } }
                safe { memoryDetails.value = more.getMemoryDetails() }
                if (tick % 5 == 0) {
                    safe { connectivity.value = more.getConnectivityInfo() }
                    safe { systemExtras.value = more.getSystemExtras() }
                }
                tick++
                safe { _battery.value = hardwareProvider.getBatterySnapshot() }
                safe { _thermal.value = hardwareProvider.getThermalReadings() }
                safe { _thermalStatus.value = hardwareProvider.getThermalStatus() }
                // Polled every 2 s: getThermalHeadroom returns NaN if called more than about once per second.
                safe { _thermalStress.value = hardwareProvider.getThermalStress(10) }
                safe { _ram.value = hardwareProvider.getMemoryUsage() }
                delay(2000)
            }
        }
    }

    /** One failing source (odd vendor kernel, missing service…) must not stop the others. */
    private inline fun safe(block: () -> Unit) {
        try { block() } catch (e: Throwable) { android.util.Log.w("Specs", "info source failed", e) }
    }

    // ------------------------------------------------------------ Upload ("Validate")

    val savedOwner: String get() = prefs.getString("owner", "") ?: ""
    val savedDenomination: String get() = prefs.getString("denomination", "") ?: ""
    val savedUrl: String get() = prefs.getString("url", "") ?: ""

    fun previewJson(owner: String, denomination: String): String =
        uploader.buildPayload(owner, denomination).toJson()

    fun suggestedFileName(denomination: String) = SpecsUpload.suggestedFileName(denomination)

    private fun remember(owner: String, denomination: String, url: String? = null) {
        prefs.edit().apply {
            putString("owner", owner.trim())
            putString("denomination", denomination.trim())
            if (url != null) putString("url", url.trim())
        }.apply()
    }

    fun sendToUrl(owner: String, denomination: String, url: String) {
        remember(owner, denomination, url)
        _uploadState.value = UploadState.Working
        viewModelScope.launch {
            _uploadState.value = try {
                val code = uploader.send(url, previewJson(owner, denomination))
                if (code in 200..299) UploadState.Success("Data sent successfully!")
                else UploadState.Error("Failed to send data (HTTP $code).")
            } catch (e: Exception) {
                UploadState.Error("Failed to send data: ${e.localizedMessage ?: e.javaClass.simpleName}")
            }
        }
    }

    fun saveToFile(owner: String, denomination: String, uri: Uri) {
        remember(owner, denomination)
        _uploadState.value = UploadState.Working
        viewModelScope.launch {
            _uploadState.value = try {
                uploader.save(uri, previewJson(owner, denomination))
                UploadState.Success("File saved successfully!")
            } catch (e: Exception) {
                UploadState.Error("Error while saving file: ${e.localizedMessage ?: e.javaClass.simpleName}")
            }
        }
    }

    fun resetUploadState() {
        _uploadState.value = UploadState.Idle
    }
}
