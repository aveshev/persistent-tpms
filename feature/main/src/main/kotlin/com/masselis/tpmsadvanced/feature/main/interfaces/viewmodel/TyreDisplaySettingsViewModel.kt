package com.masselis.tpmsadvanced.feature.main.interfaces.viewmodel

import androidx.lifecycle.ViewModel
import com.masselis.tpmsadvanced.data.app.interfaces.AppPreferences
import com.masselis.tpmsadvanced.data.unit.interfaces.UnitPreferences

internal class TyreDisplaySettingsViewModel(
    appPreferences: AppPreferences,
    unitPreferences: UnitPreferences,
) : ViewModel() {
    val showTimeSinceUpdate = appPreferences.showTimeSinceUpdate
    val showBatteryVoltage = appPreferences.showBatteryVoltage
    val magnifier = appPreferences.magnifier
    val magnifierSeconds = appPreferences.magnifierSeconds
    val theme = appPreferences.theme
    val dimDisplay = appPreferences.dimDisplay
    val dimDisplaySeconds = appPreferences.dimDisplaySeconds
    val dimDisplayDivisor = appPreferences.dimDisplayDivisor
    val pocketGuard = appPreferences.pocketGuard
    val readoutTextScale = appPreferences.readoutTextScale
    // The debug lines a readout shows, only while the debug options' switch is on
    val debugOptionsInUse = appPreferences.debugOptionsInUse
    val showSensorId = appPreferences.showSensorId
    val showSensorFlags = appPreferences.showSensorFlags
    val pressureUnit = unitPreferences.pressure
    val temperatureUnit = unitPreferences.temperature
}
