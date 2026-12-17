package com.qualcomm_toolbox.specs

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.qualcomm_toolbox.specs.data.BatterySnapshot
import com.qualcomm_toolbox.specs.data.CoreFrequency
import com.qualcomm_toolbox.specs.data.HardwareProvider
import com.qualcomm_toolbox.specs.data.MemoryUsage
import com.qualcomm_toolbox.specs.data.SensorItem
import com.qualcomm_toolbox.specs.data.SpecsUpload
import com.qualcomm_toolbox.specs.data.ThermalReading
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

    private val _thermalStatus = MutableStateFlow<String?>(null)
    val thermalStatus: StateFlow<String?> = _thermalStatus.asStateFlow()

    private val _sensors = MutableStateFlow<List<SensorItem>>(emptyList())
    val sensors: StateFlow<List<SensorItem>> = _sensors.asStateFlow()

    private val _ram = MutableStateFlow(MemoryUsage(0, 0))
    val ram: StateFlow<MemoryUsage> = _ram.asStateFlow()

    private val _storage = MutableStateFlow(MemoryUsage(0, 0))
    val storage: StateFlow<MemoryUsage> = _storage.asStateFlow()

    private val _uploadState = MutableStateFlow<UploadState>(UploadState.Idle)
    val uploadState: StateFlow<UploadState> = _uploadState.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _gpuInfo.value = hardwareProvider.getGpuInfo()
            _deviceInfo.value = hardwareProvider.getDeviceInfo()
            _systemInfo.value = hardwareProvider.getSystemInfo()
            _sensors.value = hardwareProvider.getSensors()
            _storage.value = hardwareProvider.getStorageUsage()
            while (true) {
                _cpuInfo.value = hardwareProvider.getCpuInfo()
                _cores.value = hardwareProvider.getCoreFrequencies()
                _batteryInfo.value = hardwareProvider.getBatteryInfo()
                _battery.value = hardwareProvider.getBatterySnapshot()
                _thermal.value = hardwareProvider.getThermalReadings()
                _thermalStatus.value = hardwareProvider.getThermalStatus()
                _ram.value = hardwareProvider.getMemoryUsage()
                delay(2000)
            }
        }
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
