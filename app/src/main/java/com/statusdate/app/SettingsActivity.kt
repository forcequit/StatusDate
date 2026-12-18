package com.statusdate.app

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.SeekBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.TypefaceCompat
import com.statusdate.app.databinding.ActivitySettingsBinding
import java.text.DateFormat as JavaDateFormat
import java.util.Date
import java.util.concurrent.Executors

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: Prefs
    private val io = Executors.newSingleThreadExecutor()
    private var updatingUi = false
    /** When the service is enabled, the setup card starts collapsed. */
    private var setupExpandedWhenEnabled = false

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                Toast.makeText(this, "Location permission granted", Toast.LENGTH_SHORT).show()
                WeatherUpdater.refreshNow(this) { ok ->
                    runOnUiThread {
                        updateLastUpdated()
                        updatePreview()
                        if (!ok) {
                            Toast.makeText(this, "Could not refresh temperature", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            } else {
                Toast.makeText(this, "Location permission denied — using manual fallback", Toast.LENGTH_LONG).show()
            }
            updateLocationUi()
        }

    private val wifiFinePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            updateWifiPermissionUi()
            updatePreview()
            StatusDateAccessibilityService.instance?.refreshOverlay(forceWeather = false)
            // Android 11+ never offers "Allow all the time" in the dialog, so send the user
            // to the Location permission page to pick it (needed while the overlay runs in the background).
            if (WifiSsidMonitor.hasFineLocation(this) &&
                !WifiSsidMonitor.hasBackgroundLocation(this) &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
            ) {
                Toast.makeText(
                    this,
                    "Now choose Permissions → Location → \"Allow all the time\" so the Wi-Fi name stays visible",
                    Toast.LENGTH_LONG
                ).show()
                openAppDetails()
            }
        }

    private val wifiBackgroundPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            updateWifiPermissionUi()
            updatePreview()
        }

    private fun openAppDetails() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        startActivity(intent)
    }

    private fun updateWifiPermissionUi() {
        val fine = WifiSsidMonitor.hasFineLocation(this)
        val background = WifiSsidMonitor.hasBackgroundLocation(this)
        val locationOn = WifiSsidMonitor.isLocationEnabled(this)
        val current = WifiSsidMonitor.currentSsid(this)
        val status: String
        var button: String? = null
        when {
            !fine -> {
                status = "Wi-Fi name: needs Precise location permission. The rest of the bar works without it."
                button = "Allow precise location"
            }
            !background -> {
                status = "Wi-Fi name: set Location to \"Allow all the time\", otherwise Android hides the name while StatusDate runs in the background."
                button = "Allow all the time"
            }
            !locationOn -> {
                status = "Wi-Fi name: turn on Location (the phone's Location switch) — Android hides Wi-Fi names while it is off."
                button = "Open Location settings"
            }
            current != null -> status = "Wi-Fi name access: allowed — connected to $current"
            else -> status = "Wi-Fi name access: allowed — not connected to Wi-Fi right now"
        }
        binding.wifiPermissionStatus.text = status
        binding.wifiPermissionButton.visibility = if (button == null) View.GONE else View.VISIBLE
        if (button != null) binding.wifiPermissionButton.text = button
    }

    private fun onWifiPermissionButton() {
        when {
            !WifiSsidMonitor.hasFineLocation(this) -> {
                wifiFinePermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
            !WifiSsidMonitor.hasBackgroundLocation(this) -> {
                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
                    wifiBackgroundPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                } else {
                    openAppDetails()
                }
            }
            !WifiSsidMonitor.isLocationEnabled(this) -> {
                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = Prefs(this)

        setupSpinners()
        bindInitialValues()
        wireListeners()
        updateAccessibilityStatus()
        updatePreview()
        updateLastUpdated()
        updateLocationUi()
        updateWifiPermissionUi()
    }

    override fun onResume() {
        super.onResume()
        StatusDateAccessibilityService.instance?.refreshOverlay(forceWeather = false)
        updateAccessibilityStatus()
        updatePreview()
        updateLastUpdated()
        updateLocationUi()
        updateWifiPermissionUi()
    }

    private fun setupSpinners() {
        binding.dateFormatSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            Prefs.DatePreset.entries.map { it.label }
        )
        binding.locationModeSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            Prefs.LocationMode.entries.map { it.label }
        )
        binding.fontWeightSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            Prefs.FontWeight.entries.map { it.label }
        )
        binding.textColorSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            Prefs.TextColorMode.entries.map { it.label }
        )
    }

    private fun bindInitialValues() {
        updatingUi = true
        binding.showTimeSwitch.isChecked = prefs.showTime
        binding.showDateSwitch.isChecked = prefs.showDate
        binding.use24hSwitch.isChecked = prefs.use24Hour ?: DateFormat.is24HourFormat(this)
        binding.showTempSwitch.isChecked = prefs.showTemperature
        binding.showWindSwitch.isChecked = prefs.showWind
        binding.showBatterySwitch.isChecked = prefs.showBattery
        binding.showWifiSwitch.isChecked = prefs.showWifi
        binding.fahrenheitSwitch.isChecked = prefs.useFahrenheit

        binding.dateFormatSpinner.setSelection(prefs.datePreset.ordinal)
        binding.customPatternInput.setText(prefs.customPattern)
        binding.customPatternLayout.visibility =
            if (prefs.datePreset == Prefs.DatePreset.CUSTOM) View.VISIBLE else View.GONE

        binding.locationModeSpinner.setSelection(prefs.locationMode.ordinal)
        binding.cityInput.setText(prefs.locationLabel)
        binding.latInput.setText(prefs.latitude.toString())
        binding.lonInput.setText(prefs.longitude.toString())
        binding.cityResult.text = prefs.locationLabel

        // Seek: progress 0..32 maps to adjust -8..+24
        binding.barHeightSeek.progress = (prefs.barHeightAdjustDp + 8).coerceIn(0, 32)
        binding.hPaddingSeek.progress = prefs.horizontalPaddingDp.coerceIn(0, 36)
        binding.fontSizeSeek.progress = ((prefs.fontSizeSp - 10f).toInt()).coerceIn(0, 10)
        binding.fontWeightSpinner.setSelection(prefs.fontWeight.ordinal)
        binding.textColorSpinner.setSelection(prefs.textColorMode.ordinal)
        binding.customColorInput.setText(prefs.customColorHex)
        binding.customColorGroup.visibility =
            if (prefs.textColorMode == Prefs.TextColorMode.CUSTOM) View.VISIBLE else View.GONE
        binding.bgColorInput.setText(prefs.backgroundColorHex)
        binding.bgOpacitySeek.progress = prefs.backgroundOpacity

        refreshAppearanceLabels()
        updatingUi = false
    }

    private fun wireListeners() {
        binding.setupCardHeader.setOnClickListener {
            if (StatusDateAccessibilityService.isAccessibilityEnabled(this)) {
                setupExpandedWhenEnabled = !setupExpandedWhenEnabled
                applySetupCardState(accessibilityEnabled = true)
            }
        }
        binding.openAppInfoButton.setOnClickListener { openAppDetails() }
        binding.openAccessibilityButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        binding.showTimeSwitch.setOnCheckedChangeListener { _, checked ->
            if (updatingUi) return@setOnCheckedChangeListener
            prefs.showTime = checked
            updatePreview()
        }
        binding.showDateSwitch.setOnCheckedChangeListener { _, checked ->
            if (updatingUi) return@setOnCheckedChangeListener
            prefs.showDate = checked
            updatePreview()
        }
        binding.use24hSwitch.setOnCheckedChangeListener { _, checked ->
            if (updatingUi) return@setOnCheckedChangeListener
            prefs.use24Hour = checked
            updatePreview()
        }
        binding.showTempSwitch.setOnCheckedChangeListener { _, checked ->
            if (updatingUi) return@setOnCheckedChangeListener
            prefs.showTemperature = checked
            updatePreview()
            if (checked) WeatherUpdater.refreshIfStale(this, force = true)
        }
        binding.showWindSwitch.setOnCheckedChangeListener { _, checked ->
            if (updatingUi) return@setOnCheckedChangeListener
            prefs.showWind = checked
            updatePreview()
            if (checked) WeatherUpdater.refreshIfStale(this, force = true)
        }
        binding.showBatterySwitch.setOnCheckedChangeListener { _, checked ->
            if (updatingUi) return@setOnCheckedChangeListener
            prefs.showBattery = checked
            updatePreview()
        }
        binding.showWifiSwitch.setOnCheckedChangeListener { _, checked ->
            if (updatingUi) return@setOnCheckedChangeListener
            prefs.showWifi = checked
            updateWifiPermissionUi()
            updatePreview()
        }
        binding.wifiPermissionButton.setOnClickListener { onWifiPermissionButton() }
        binding.fahrenheitSwitch.setOnCheckedChangeListener { _, checked ->
            if (updatingUi) return@setOnCheckedChangeListener
            prefs.useFahrenheit = checked
            updatePreview()
        }

        binding.dateFormatSpinner.onItemSelectedListener = simpleSpinnerListener {
            if (updatingUi) return@simpleSpinnerListener
            prefs.datePreset = Prefs.DatePreset.entries[it]
            binding.customPatternLayout.visibility =
                if (prefs.datePreset == Prefs.DatePreset.CUSTOM) View.VISIBLE else View.GONE
            updatePreview()
        }

        binding.customPatternInput.addTextChangedListener(simpleWatcher {
            if (updatingUi) return@simpleWatcher
            prefs.customPattern = it
            updatePreview()
        })

        binding.locationModeSpinner.onItemSelectedListener = simpleSpinnerListener {
            if (updatingUi) return@simpleSpinnerListener
            prefs.locationMode = Prefs.LocationMode.entries[it]
            updateLocationUi()
            WeatherUpdater.refreshIfStale(this, force = true)
        }

        binding.grantLocationButton.setOnClickListener {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        binding.searchCityButton.setOnClickListener { searchCity() }
        binding.saveLocationButton.setOnClickListener { saveManualCoordinates() }

        binding.refreshTempButton.setOnClickListener {
            binding.refreshTempButton.isEnabled = false
            WeatherUpdater.refreshNow(this) { ok ->
                runOnUiThread {
                    binding.refreshTempButton.isEnabled = true
                    updateLastUpdated()
                    updatePreview()
                    Toast.makeText(
                        this,
                        if (ok) "Temperature updated" else "Refresh failed — showing cached value",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        binding.barHeightSeek.setOnSeekBarChangeListener(simpleSeek { progress ->
            if (updatingUi) return@simpleSeek
            prefs.barHeightAdjustDp = progress - 8
            refreshAppearanceLabels()
        })
        binding.hPaddingSeek.setOnSeekBarChangeListener(simpleSeek { progress ->
            if (updatingUi) return@simpleSeek
            prefs.horizontalPaddingDp = progress
            refreshAppearanceLabels()
        })
        binding.fontSizeSeek.setOnSeekBarChangeListener(simpleSeek { progress ->
            if (updatingUi) return@simpleSeek
            prefs.fontSizeSp = 10f + progress
            refreshAppearanceLabels()
            updatePreview()
        })
        binding.bgOpacitySeek.setOnSeekBarChangeListener(simpleSeek { progress ->
            if (updatingUi) return@simpleSeek
            prefs.backgroundOpacity = progress
            refreshAppearanceLabels()
            updatePreview()
        })

        binding.fontWeightSpinner.onItemSelectedListener = simpleSpinnerListener {
            if (updatingUi) return@simpleSpinnerListener
            prefs.fontWeight = Prefs.FontWeight.entries[it]
            updatePreview()
        }

        binding.textColorSpinner.onItemSelectedListener = simpleSpinnerListener {
            if (updatingUi) return@simpleSpinnerListener
            prefs.textColorMode = Prefs.TextColorMode.entries[it]
            binding.customColorGroup.visibility =
                if (prefs.textColorMode == Prefs.TextColorMode.CUSTOM) View.VISIBLE else View.GONE
            updatePreview()
        }

        binding.applyColorButton.setOnClickListener {
            val hex = StatusDateAccessibilityService.normalizeHex(
                binding.customColorInput.text?.toString().orEmpty()
            )
            try {
                Color.parseColor(hex)
                prefs.customColorHex = hex
                updatePreview()
            } catch (_: Exception) {
                Toast.makeText(this, "Invalid text color", Toast.LENGTH_SHORT).show()
            }
        }

        binding.applyBgColorButton.setOnClickListener {
            val hex = StatusDateAccessibilityService.normalizeHex(
                binding.bgColorInput.text?.toString().orEmpty()
            )
            try {
                Color.parseColor(hex)
                prefs.backgroundColorHex = hex
                updatePreview()
            } catch (_: Exception) {
                Toast.makeText(this, "Invalid background color", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun searchCity() {
        val query = binding.cityInput.text?.toString().orEmpty()
        if (query.isBlank()) {
            Toast.makeText(this, "Enter a city name", Toast.LENGTH_SHORT).show()
            return
        }
        binding.searchCityButton.isEnabled = false
        io.execute {
            try {
                val results = WeatherRepository.searchCity(query)
                runOnUiThread {
                    binding.searchCityButton.isEnabled = true
                    if (results.isEmpty()) {
                        binding.cityResult.text = "No results"
                        Toast.makeText(this, "No cities found", Toast.LENGTH_SHORT).show()
                        return@runOnUiThread
                    }
                    val first = results.first()
                    prefs.latitude = first.latitude
                    prefs.longitude = first.longitude
                    prefs.locationLabel = first.displayLabel()
                    prefs.locationMode = Prefs.LocationMode.MANUAL
                    updatingUi = true
                    binding.latInput.setText(first.latitude.toString())
                    binding.lonInput.setText(first.longitude.toString())
                    binding.cityResult.text = first.displayLabel()
                    binding.locationModeSpinner.setSelection(Prefs.LocationMode.MANUAL.ordinal)
                    updatingUi = false
                    WeatherUpdater.refreshNow(this) { ok ->
                        runOnUiThread {
                            updateLastUpdated()
                            updatePreview()
                            Toast.makeText(
                                this,
                                if (ok) "Using ${first.displayLabel()}" else "Location saved, temp refresh failed",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    binding.searchCityButton.isEnabled = true
                    Toast.makeText(this, "Search failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun saveManualCoordinates() {
        val lat = binding.latInput.text?.toString()?.toDoubleOrNull()
        val lon = binding.lonInput.text?.toString()?.toDoubleOrNull()
        if (lat == null || lon == null || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
            Toast.makeText(this, "Enter valid latitude / longitude", Toast.LENGTH_SHORT).show()
            return
        }
        prefs.latitude = lat
        prefs.longitude = lon
        prefs.locationMode = Prefs.LocationMode.MANUAL
        if (prefs.locationLabel.isBlank()) {
            prefs.locationLabel = "%.3f, %.3f".format(lat, lon)
        }
        WeatherUpdater.refreshNow(this) { ok ->
            runOnUiThread {
                updateLastUpdated()
                updatePreview()
                Toast.makeText(
                    this,
                    if (ok) "Location saved" else "Location saved, temp refresh failed",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun updateLocationUi() {
        val deviceMode = prefs.locationMode == Prefs.LocationMode.DEVICE
        binding.manualLocationGroup.visibility = if (deviceMode) View.GONE else View.VISIBLE
        val needsPermission = deviceMode && !LocationHelper.hasCoarsePermission(this)
        binding.grantLocationButton.visibility = if (needsPermission) View.VISIBLE else View.GONE
    }

    private fun updateAccessibilityStatus() {
        applySetupCardState(
            accessibilityEnabled = StatusDateAccessibilityService.isAccessibilityEnabled(this)
        )
    }

    private fun applySetupCardState(accessibilityEnabled: Boolean) {
        if (accessibilityEnabled) {
            binding.setupCardTitle.text = getString(R.string.setup_title_done)
            binding.accessibilityStatus.text =
                if (setupExpandedWhenEnabled) getString(R.string.accessibility_enabled)
                else getString(R.string.setup_tap_to_expand)
            binding.accessibilityStatus.setTextColor(
                ContextCompat.getColor(this, R.color.sd_accent)
            )
            binding.setupCardChevron.visibility = View.VISIBLE
            binding.setupCardChevron.text = if (setupExpandedWhenEnabled) "▴" else "▾"
            binding.setupCardBody.visibility =
                if (setupExpandedWhenEnabled) View.VISIBLE else View.GONE
        } else {
            binding.setupCardTitle.text = getString(R.string.setup_title)
            binding.accessibilityStatus.text = getString(R.string.accessibility_disabled)
            binding.accessibilityStatus.setTextColor(
                ContextCompat.getColor(this, R.color.sd_muted)
            )
            binding.setupCardChevron.visibility = View.GONE
            binding.setupCardBody.visibility = View.VISIBLE
        }
    }

    private fun updatePreview() {
        val use24 = prefs.use24Hour ?: DateFormat.is24HourFormat(this)
        val battery = BatteryHelper.read(this)
        val left = DateFormatter.formatLeft(
            showTime = prefs.showTime,
            showDate = prefs.showDate,
            use24Hour = use24,
            datePattern = prefs.activeDatePattern()
        )
        val wifi = if (prefs.showWifi) {
            WifiSsidMonitor.forDisplay(WifiSsidMonitor.currentSsid(this))
        } else {
            null
        }
        binding.previewLeft.text = when {
            wifi.isNullOrEmpty() -> left
            left.isEmpty() -> wifi
            else -> "$left  $wifi"
        }
        binding.previewRight.text = DateFormatter.formatRight(
            showTemperature = prefs.showTemperature,
            cachedTempC = prefs.cachedTempC,
            useFahrenheit = prefs.useFahrenheit,
            showWind = prefs.showWind,
            cachedWindSpeedKmh = prefs.cachedWindSpeedKmh,
            cachedWindDirectionDeg = prefs.cachedWindDirectionDeg,
            showBattery = prefs.showBattery,
            batteryPercent = battery?.percent,
            batteryCharging = battery?.charging == true
        )

        val textColor = previewTextColor()
        val weight = when (prefs.fontWeight) {
            Prefs.FontWeight.NORMAL -> 400
            Prefs.FontWeight.MEDIUM -> 500
            Prefs.FontWeight.BOLD -> 700
        }
        val typeface = TypefaceCompat.create(
            this,
            Typeface.create("sans-serif", Typeface.NORMAL),
            weight,
            false
        )
        listOf(binding.previewLeft, binding.previewRight).forEach { tv ->
            tv.setTextColor(textColor)
            tv.typeface = typeface
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, prefs.fontSizeSp)
        }

        val bgBase = try {
            Color.parseColor(StatusDateAccessibilityService.normalizeHex(prefs.backgroundColorHex))
        } catch (_: Exception) {
            Color.BLACK
        }
        val alpha = ((prefs.backgroundOpacity / 100f) * 255f).toInt()
        binding.previewBar.setBackgroundColor(ColorUtils.setAlphaComponent(bgBase, alpha))
    }

    private fun previewTextColor(): Int {
        return when (prefs.textColorMode) {
            Prefs.TextColorMode.WHITE, Prefs.TextColorMode.AUTO -> Color.WHITE
            Prefs.TextColorMode.BLACK -> Color.BLACK
            Prefs.TextColorMode.CUSTOM -> try {
                Color.parseColor(StatusDateAccessibilityService.normalizeHex(prefs.customColorHex))
            } catch (_: Exception) {
                Color.WHITE
            }
        }
    }

    private fun updateLastUpdated() {
        val ms = prefs.lastTempFetchMs
        binding.lastUpdatedText.text = if (ms <= 0L) {
            getString(R.string.last_updated)
        } else {
            val formatted = JavaDateFormat.getDateTimeInstance(
                JavaDateFormat.MEDIUM,
                JavaDateFormat.SHORT
            ).format(Date(ms))
            "Last updated: $formatted"
        }
    }

    private fun refreshAppearanceLabels() {
        val adjust = prefs.barHeightAdjustDp
        val sign = if (adjust >= 0) "+$adjust" else "$adjust"
        binding.barHeightLabel.text = "Bar height adjust (dp): $sign"
        binding.hPaddingLabel.text = "Horizontal padding (dp): ${prefs.horizontalPaddingDp}"
        binding.fontSizeLabel.text = "Font size (sp): ${prefs.fontSizeSp.toInt()}"
        binding.bgOpacityLabel.text = "Background opacity: ${prefs.backgroundOpacity}%"
    }

    private fun simpleSpinnerListener(block: (Int) -> Unit): AdapterView.OnItemSelectedListener {
        return object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                block(position)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    private fun simpleSeek(block: (Int) -> Unit): SeekBar.OnSeekBarChangeListener {
        return object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) block(progress)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        }
    }

    private fun simpleWatcher(block: (String) -> Unit): TextWatcher {
        return object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                block(s?.toString().orEmpty())
            }
        }
    }
}
