package com.masselis.tpmsadvanced.feature.main.interfaces.composable

import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.masselis.tpmsadvanced.core.ui.viewModel
import com.masselis.tpmsadvanced.data.vehicle.model.Sensor
import com.masselis.tpmsadvanced.data.vehicle.model.SensorVariant
import com.masselis.tpmsadvanced.data.vehicle.model.SensorBrand.PECHAM
import com.masselis.tpmsadvanced.data.vehicle.model.SensorLocation.FRONT_RIGHT
import com.masselis.tpmsadvanced.data.vehicle.model.Vehicle.Kind.Location
import com.masselis.tpmsadvanced.feature.main.R
import com.masselis.tpmsadvanced.feature.main.interfaces.viewmodel.TyreActionsViewModel
import com.masselis.tpmsadvanced.feature.main.interfaces.viewmodel.TyreActionsViewModel.State
import com.masselis.tpmsadvanced.feature.main.ioc.tyre.TyreBindings.Companion.TyreActionsViewModel
import com.masselis.tpmsadvanced.feature.main.ioc.tyre.TyreComponent.Companion.TyreComponent
import com.masselis.tpmsadvanced.feature.main.ioc.tyre.TyreComponent.Companion.keyed
import com.masselis.tpmsadvanced.feature.main.ioc.vehicle.VehicleComponent
import kotlinx.coroutines.launch
import com.masselis.tpmsadvanced.core.common.R as CommonR
import androidx.compose.ui.res.stringResource

/** How far a location's outline reaches past its tyre and readout */
internal val OUTLINE_OUTSET = 6.dp
/** A location's outline's corners */
private val OUTLINE_SHAPE = RoundedCornerShape(12.dp)

/** A titled location's frame without an outline, see [TyreTapArea] */
internal val FRAME_WIDTH = 1.dp

/** A location a moving sensor went through, greyed out */
private const val PASSED_ALPHA = .38f

/**
 * Covers a location's tyre and readout. Tapping it assigns a sensor while there's none, and
 * manages the assigned one while [isManaging]. It's outlined whenever it can be tapped. While a
 * sensor is moving ([move]), tapping it sends that sensor here: the location the sensor waits at
 * blinks, those it went through are greyed out.
 */
@Suppress("LongMethod", "CyclomaticComplexMethod")
@Composable
internal fun TyreTapArea(
    location: Location,
    isManaging: Boolean,
    scanQrCode: (Location) -> Unit,
    scanBluetooth: (Location) -> Unit,
    move: TyreMove?,
    startMove: (Location) -> Unit,
    canMove: Boolean,
    modifier: Modifier = Modifier,
    calibrate: (Int) -> Unit = {},
    /** Opens the history of the sensor with this id */
    history: (Int) -> Unit = {},
    onOutlinePositioned: ((Location, Rect) -> Unit)? = null,
    /**
     * Written on its border, it's then always framed: by its outline while it has one, thinly in
     * the content's color otherwise
     */
    title: String? = null,
    vehicleComponent: VehicleComponent = LocalVehicleComponent.current,
    viewModel: TyreActionsViewModel = vehicleComponent
        .TyreComponent(location)
        .let { viewModel(it.keyed()) { it.TyreActionsViewModel() } },
) {
    val state by viewModel.stateFlow.collectAsState()
    // A dialog to assign a sensor, or to manage the assigned one
    var isOpen by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var isMovingToVehicle by rememberSaveable { mutableStateOf(false) }
    val pageActions = LocalManageSensorsActions.current
    val scope = rememberCoroutineScope()
    val isUnassigned = state is State.Unassigned
    val isWaiting = move?.chain?.last == location
    // Gone through by the chain, unless it can close on it
    val isInChain = move?.chain?.let { location in it.locations && move.canTap(location).not() } == true
    val onTap: (() -> Unit)? = when {
        move != null -> if (move.canTap(location)) ({ move.onTap(location) }) else null
        state is State.Unassigned || (state is State.Assigned && isManaging) -> ({ isOpen = true })
        else -> null
    }
    val outline = when {
        isWaiting -> MaterialTheme.colorScheme.primary.takeIf { isFirstBlinkPhase(WAITING_BLINK) } ?: Color.Transparent
        isInChain -> MaterialTheme.colorScheme.onSurface.copy(alpha = PASSED_ALPHA)
        isManaging || isUnassigned -> MaterialTheme.colorScheme.primary
        else -> null
    }
    val frame = outline ?: MaterialTheme.colorScheme.onBackground.takeIf { title != null }
    val titleStyle = MaterialTheme.typography.labelMedium
    val measurer = rememberTextMeasurer()
    val fittedDensity = rememberFittedTextDensity()
    // The title's lower half is inside the outline, which reaches that much higher to keep it off
    // the readout, however large the text is
    val titleInset = remember(title, titleStyle, fittedDensity) {
        title?.let { measurer.measure(it, titleStyle, density = fittedDensity).size.height / 2 } ?: 0
    }
    Box(
        modifier
            .outset(OUTLINE_OUTSET, extraTop = titleInset)
            // Only where it's drawn: where it isn't, nothing can be seen going past the screen or
            // under another
            .run { if (frame != null) fitsText(location, TextFitPart.TAP_AREA) else this }
            .run {
                onOutlinePositioned
                    ?.let { report -> onGloballyPositioned { report(location, it.boundsInWindow()) } }
                    ?: this
            }
            .reportsFrame(location, isDrawn = frame != null, titleInset = titleInset)
    ) {
        Box(
            Modifier
                .matchParentSize()
                .run { frame?.let { border(if (outline != null) 2.dp else FRAME_WIDTH, it, OUTLINE_SHAPE) } ?: this }
                .clip(OUTLINE_SHAPE)
                .run { onTap?.let { clickable(onClick = it) } ?: this }
                .testTag(TyreTapAreaTags.root(location))
        )
        // Over the border, which draws over what it's around, and out of its clip
        if (title != null && frame != null) FittedText {
            Text(
                text = title,
                color = frame,
                style = titleStyle,
                modifier = Modifier
                    .padding(start = 12.dp)
                    // Centered on the border
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        layout(placeable.width, placeable.height) { placeable.place(0, -placeable.height / 2) }
                    }
                    // Cuts the border
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 4.dp),
            )
        }
    }
    (state as? State.Assigned)
        ?.takeIf { isOpen }
        ?.also { assigned ->
            // Only while it's open, rather than for every tyre of every screen
            val otherVehicles by viewModel.otherVehicles.collectAsState()
            ManageSensorDialog(
                location = location,
                sensor = assigned.sensor,
                variant = assigned.variant,
                move = { isOpen = false; startMove(location) },
                canMove = canMove,
                moveToVehicle = { isOpen = false; isMovingToVehicle = true },
                canMoveToVehicle = otherVehicles.isNotEmpty(),
                calibrate = { isOpen = false; calibrate(assigned.sensor.id) },
                history = { isOpen = false; history(assigned.sensor.id) },
                delete = { isOpen = false; confirmDelete = true },
                onDismissRequest = { isOpen = false },
            )
        }
    (state as? State.Assigned)
        ?.takeIf { isMovingToVehicle }
        ?.also {
            val otherVehicles by viewModel.otherVehicles.collectAsState()
            MoveToVehicleDialog(
                location = location,
                otherVehicles = otherVehicles,
                open = { vehicle ->
                    isMovingToVehicle = false
                    pageActions?.moveToVehicle?.invoke(location, vehicle)
                },
                move = { vehicle, target, swap ->
                    isMovingToVehicle = false
                    scope.launch {
                        viewModel.moveToVehicle(vehicle, target, swap)
                        pageActions?.snackbarHostState?.showSnackbar(movedMessage(vehicle, target, swap))
                    }
                },
                onDismissRequest = { isMovingToVehicle = false },
            )
        }
    (state as? State.Unassigned)
        ?.takeIf { isOpen }
        ?.also { unassigned ->
            AssignSensorDialog(
                location = location,
                detected = unassigned.detected,
                scanQrCode = { isOpen = false; scanQrCode(location) },
                scanBluetooth = { isOpen = false; scanBluetooth(location) },
                assignDetected = { viewModel.assign(it); isOpen = false },
                onDismissRequest = { isOpen = false },
            )
        }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        text = {
            Text(
                buildString {
                    append(stringResource(CommonR.string.remove_the_sensor_from_the))
                    appendLoc(location)
                    append(stringResource(CommonR.string.this_cannot_be_undone))
                }
            )
        },
        dismissButton = {
            TextButton(
                onClick = { confirmDelete = false },
                modifier = Modifier.testTag(TyreTapAreaTags.cancelDelete),
            ) { Text(stringResource(CommonR.string.cancel)) }
        },
        confirmButton = {
            TextButton(
                onClick = { viewModel.delete(); confirmDelete = false },
                modifier = Modifier.testTag(TyreTapAreaTags.confirmDelete),
            ) { Text(stringResource(CommonR.string.remove_4)) }
        },
        modifier = Modifier.testTag(TyreTapAreaTags.deleteDialog),
    )
}

/**
 * Whether this location's outline is drawn, see [TyreTapArea]: while it has no sensor, or while
 * its sensors are managed
 */
@Composable
internal fun Location.isOutlined(
    isManaging: Boolean,
    vehicleComponent: VehicleComponent = LocalVehicleComponent.current,
): Boolean {
    val state by vehicleComponent
        .TyreComponent(this)
        .let { component -> viewModel(component.keyed()) { component.TyreActionsViewModel() } }
        .stateFlow
        .collectAsState()
    return isManaging || state is State.Unassigned
}

/** Grows by [outset] on every side, and [extraTop] pixels more on top, around what it's laid out on */
private fun Modifier.outset(outset: Dp, extraTop: Int = 0) = layout { measurable, constraints ->
    val side = outset.roundToPx()
    val extraWidth = side * 2
    val extraHeight = side * 2 + extraTop
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = constraints.minWidth + extraWidth,
            maxWidth = constraints.maxWidth + extraWidth,
            minHeight = constraints.minHeight + extraHeight,
            maxHeight = constraints.maxHeight + extraHeight,
        )
    )
    layout(placeable.width - extraWidth, placeable.height - extraHeight) {
        placeable.place(-side, -side - extraTop)
    }
}

/** What can be done with the [sensor] assigned to [location], under its position, brand and id */
@Suppress("LongMethod", "LongParameterList")
@Composable
private fun ManageSensorDialog(
    location: Location,
    sensor: Sensor,
    variant: SensorVariant?,
    move: () -> Unit,
    canMove: Boolean,
    moveToVehicle: () -> Unit,
    canMoveToVehicle: Boolean,
    calibrate: () -> Unit,
    history: () -> Unit,
    delete: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isShowingModel by rememberSaveable { mutableStateOf(false) }
    if (isShowingModel) SensorModelInfoDialog(sensor.brand, variant, { isShowingModel = false })
    OptionsDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Column {
                Text(buildString { appendLoc(location, withType = false, capitalized = true) })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(CommonR.string.type, sensor.brand.label(variant)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag(TyreTapAreaTags.brand),
                    )
                    IconButton(
                        onClick = { isShowingModel = true },
                        modifier = Modifier.testTag(TyreTapAreaTags.modelInfo),
                    ) {
                        Icon(
                            ImageVector.vectorResource(R.drawable.info_24px),
                            stringResource(CommonR.string.about_this_sensor_model),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Text(
                    "ID: ${sensor.id.asSensorId(sensor.brand)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column {
                DialogOption(
                    icon = { Icon(ImageVector.vectorResource(R.drawable.swap_horizontal_24px), null) },
                    title = stringResource(CommonR.string.move_swap),
                    subtitle = stringResource(CommonR.string.assign_this_sensor_to_another_wheel),
                    onClick = move,
                    isEnabled = canMove,
                    modifier = Modifier.testTag(TyreTapAreaTags.move),
                )
                DialogOption(
                    icon = { Icon(ImageVector.vectorResource(R.drawable.directions_car_24px), null) },
                    title = stringResource(CommonR.string.move_to_another_vehicle),
                    subtitle = stringResource(CommonR.string.assign_this_sensor_to_a_wheel_of),
                    onClick = moveToVehicle,
                    isEnabled = canMoveToVehicle,
                    modifier = Modifier.testTag(TyreTapAreaTags.moveToVehicle),
                )
                DialogOption(
                    icon = { Icon(ImageVector.vectorResource(R.drawable.tune_24px), null) },
                    title = stringResource(CommonR.string.calibrate),
                    subtitle = stringResource(CommonR.string.correct_this_sensor_s_pressure_readings),
                    onClick = calibrate,
                    modifier = Modifier.testTag(TyreTapAreaTags.calibrate),
                )
                DialogOption(
                    icon = { Icon(ImageVector.vectorResource(R.drawable.history_24px), null) },
                    title = stringResource(CommonR.string.history),
                    subtitle = stringResource(CommonR.string.every_reading_stored_for_this_sensor),
                    onClick = history,
                    modifier = Modifier.testTag(TyreTapAreaTags.history),
                )
                DialogOption(
                    icon = { Icon(ImageVector.vectorResource(R.drawable.delete_24px), null) },
                    title = stringResource(CommonR.string.delete_2),
                    subtitle = buildString {
                        append(stringResource(CommonR.string.remove_this_sensor_from_the))
                        appendLoc(location)
                    },
                    onClick = delete,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag(TyreTapAreaTags.delete),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismissRequest,
                modifier = Modifier.testTag(TyreTapAreaTags.manageCancel),
            ) { Text(stringResource(CommonR.string.cancel)) }
        },
        modifier = modifier.testTag(TyreTapAreaTags.manageDialog),
    )
}

@Preview
@Composable
internal fun ManageSensorDialogPreview() {
    ManageSensorDialog(
        Location.Wheel(FRONT_RIGHT),
        Sensor(0x0A0B0C, Location.Wheel(FRONT_RIGHT), PECHAM),
        variant = null,
        move = {},
        canMove = true,
        moveToVehicle = {},
        canMoveToVehicle = true,
        calibrate = {},
        history = {},
        delete = {},
        onDismissRequest = {},
    )
}

@Suppress("ConstPropertyName")
internal object TyreTapAreaTags {
    fun root(location: Location) = "TyreTapAreaTags_root_$location"
    const val manageDialog = "TyreTapAreaTags_manageDialog"
    const val brand = "TyreTapAreaTags_brand"
    const val modelInfo = "TyreTapAreaTags_modelInfo"
    const val move = "TyreTapAreaTags_move"
    const val moveToVehicle = "TyreTapAreaTags_moveToVehicle"
    const val calibrate = "TyreTapAreaTags_calibrate"
    const val history = "TyreTapAreaTags_history"
    const val delete = "TyreTapAreaTags_delete"
    const val manageCancel = "TyreTapAreaTags_manageCancel"
    const val deleteDialog = "TyreTapAreaTags_deleteDialog"
    const val confirmDelete = "TyreTapAreaTags_confirmDelete"
    const val cancelDelete = "TyreTapAreaTags_cancelDelete"
}
