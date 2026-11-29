package com.masselis.tpmsadvanced.feature.main.interfaces.composable

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.masselis.tpmsadvanced.data.vehicle.model.SensorBrand
import com.masselis.tpmsadvanced.data.vehicle.model.SensorBrand.BEKUBEE_KY
import com.masselis.tpmsadvanced.data.vehicle.model.SensorBrand.BEKUBEE_TPMS
import com.masselis.tpmsadvanced.data.vehicle.model.SensorBrand.PECHAM
import com.masselis.tpmsadvanced.data.vehicle.model.SensorBrand.SYSGRATION
import com.masselis.tpmsadvanced.data.vehicle.model.SensorBrand.SY_4300
import com.masselis.tpmsadvanced.data.vehicle.model.SensorBrand.TC_TPMS
import com.masselis.tpmsadvanced.data.vehicle.model.SensorBrand.WICARLINK
import com.masselis.tpmsadvanced.data.vehicle.model.SensorBrand.YC_0001
import com.masselis.tpmsadvanced.data.vehicle.model.SensorVariant
import com.masselis.tpmsadvanced.data.vehicle.model.SensorVariant.V1
import com.masselis.tpmsadvanced.data.vehicle.model.SensorVariant.V2
import com.masselis.tpmsadvanced.core.common.R as CommonR

/**
 * What's known of the [brand]'s sensors, of the kind [variant] when it makes several: how often they
 * update, the steps they read the pressure in and whether they detect the wheel turning, as measured
 * with the app. The same as the sensor models page (docs/sensors.md), which lists them all and is
 * linked at the bottom: change both together.
 */
@Composable
internal fun SensorModelInfoDialog(
    brand: SensorBrand,
    variant: SensorVariant?,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val modelsUrl = stringResource(CommonR.string.sensor_models_url)
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(brand.label(variant)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                brand.description(variant)
                    ?.also { description ->
                        listOf(
                            CommonR.string.sensor_updates to description.updates,
                            CommonR.string.sensor_pressure_steps to description.steps,
                            CommonR.string.sensor_wheel_rotation to description.rotation,
                        ).forEach { (title, text) ->
                            Text(
                                stringResource(title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(stringResource(text), modifier = Modifier.padding(bottom = 12.dp))
                        }
                    }
                    ?: Text(
                        stringResource(
                            if (brand == WICARLINK) CommonR.string.sensor_model_wicarlink_unknown
                            else CommonR.string.sensor_model_not_measured
                        ),
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                TextButton(
                    onClick = { uriHandler.openUri(modelsUrl) },
                    modifier = Modifier.testTag(SensorModelInfoDialogTags.otherSensors),
                ) { Text(stringResource(CommonR.string.other_supported_sensors)) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) { Text(stringResource(CommonR.string.close)) }
        },
        modifier = modifier,
    )
}

/** A model's description, see [SensorModelInfoDialog] */
private data class Description(
    @StringRes val updates: Int,
    @StringRes val steps: Int,
    @StringRes val rotation: Int,
)

/** null for the models not measured yet, and for a Wicarlink sensor of an unknown kind */
private fun SensorBrand.description(variant: SensorVariant?): Description? = when (this) {
    WICARLINK -> when (variant) {
        V1 -> Description(
            CommonR.string.sensor_updates_wicarlink_v1,
            CommonR.string.sensor_steps_wicarlink_v1,
            CommonR.string.sensor_rotation_not_detected,
        )

        V2 -> Description(
            CommonR.string.sensor_updates_wicarlink_v2,
            CommonR.string.sensor_steps_wicarlink_v2,
            CommonR.string.sensor_rotation_wicarlink_v2,
        )

        null -> null
    }

    PECHAM -> Description(
        CommonR.string.sensor_updates_pecham,
        CommonR.string.sensor_steps_pecham,
        CommonR.string.sensor_rotation_pecham,
    )

    TC_TPMS -> Description(
        CommonR.string.sensor_updates_tc_tpms,
        CommonR.string.sensor_steps_tc_tpms,
        CommonR.string.sensor_rotation_not_detected,
    )

    SY_4300 -> Description(
        CommonR.string.sensor_updates_sy_4300,
        CommonR.string.sensor_steps_sy_4300,
        CommonR.string.sensor_rotation_not_detected,
    )

    BEKUBEE_KY, BEKUBEE_TPMS, SYSGRATION, YC_0001 -> null
}

internal object SensorModelInfoDialogTags {
    const val otherSensors = "SensorModelInfoDialogTags_otherSensors"
}

@Preview
@Composable
internal fun SensorModelInfoDialogPreview() {
    SensorModelInfoDialog(SY_4300, null, {})
}

@Preview
@Composable
internal fun SensorModelInfoDialogUnknownPreview() {
    SensorModelInfoDialog(SYSGRATION, null, {})
}
