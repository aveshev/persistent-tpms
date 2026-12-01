@file:Suppress("MaxLineLength", "LongMethod")

package com.masselis.tpmsadvanced.feature.main.interfaces.composable

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.constraintlayout.compose.ConstrainScope
import androidx.constraintlayout.compose.ConstrainedLayoutReference
import androidx.constraintlayout.compose.ConstraintLayout
import androidx.constraintlayout.compose.ConstraintLayoutBaseScope.HorizontalAnchor
import androidx.constraintlayout.compose.ConstraintLayoutScope
import androidx.constraintlayout.compose.Dimension
import com.masselis.tpmsadvanced.core.ui.KeepScreenOn
import com.masselis.tpmsadvanced.core.ui.isWideWindow
import androidx.lifecycle.viewmodel.compose.viewModel
import com.masselis.tpmsadvanced.core.ui.viewModel
import com.masselis.tpmsadvanced.data.unit.model.PressureUnit
import com.masselis.tpmsadvanced.data.unit.model.PressureUnit.BAR
import com.masselis.tpmsadvanced.data.unit.model.PressureUnit.KILO_PASCAL
import com.masselis.tpmsadvanced.data.unit.model.PressureUnit.PSI
import com.masselis.tpmsadvanced.data.vehicle.model.SensorLocation
import com.masselis.tpmsadvanced.data.vehicle.model.SensorLocation.Axle.FRONT
import com.masselis.tpmsadvanced.data.vehicle.model.SensorLocation.Axle.REAR
import com.masselis.tpmsadvanced.data.vehicle.model.SensorLocation.FRONT_LEFT
import com.masselis.tpmsadvanced.data.vehicle.model.SensorLocation.FRONT_RIGHT
import com.masselis.tpmsadvanced.data.vehicle.model.SensorLocation.REAR_LEFT
import com.masselis.tpmsadvanced.data.vehicle.model.SensorLocation.REAR_RIGHT
import com.masselis.tpmsadvanced.data.vehicle.model.SensorLocation.Side.LEFT
import com.masselis.tpmsadvanced.data.vehicle.model.SensorLocation.Side.RIGHT
import com.masselis.tpmsadvanced.data.vehicle.model.Vehicle.Kind
import com.masselis.tpmsadvanced.data.vehicle.model.Vehicle.Kind.Location
import com.masselis.tpmsadvanced.feature.main.R
import com.masselis.tpmsadvanced.feature.main.ioc.Bindings.Companion.TyreDisplaySettingsViewModel
import com.masselis.tpmsadvanced.feature.main.ioc.vehicle.VehicleBindings.Companion.VehicleSettingsViewModel
import com.masselis.tpmsadvanced.feature.main.ioc.vehicle.VehicleComponent
import com.masselis.tpmsadvanced.feature.main.ioc.vehicle.VehicleComponent.Factory.Companion.key
import com.masselis.tpmsadvanced.feature.main.model.MoveChain
import java.text.DecimalFormatSymbols
import kotlin.math.roundToInt
import kotlin.math.sqrt
import com.masselis.tpmsadvanced.core.common.R as CommonR
import androidx.compose.ui.res.stringResource

/*
 * Every vehicle image is drawn on a 208:462 canvas, but the car with a spare's cropped to its
 * drawing, see [spareCarY], centered and taking `imageHeight` (0..1) of the available height.
 * Tyres are placed and sized as fractions of that image so they stay on the
 * drawn wheels whatever the screen size or orientation. Texts and buttons keep a fixed size to
 * remain readable.
 */
private const val IMAGE_RATIO = 208f / 462f

/*
 * The image is as tall as possible, up to the height less a [VERTICAL_MARGIN] at the top and the
 * bottom, while leaving room on each side for the widest readout text, its [READOUT_GAP] and a
 * [SCREEN_MARGIN], so readouts are never cut by the screen edges. On narrow screens (portrait) the
 * width decides, down to [MIN_IMAGE_HEIGHT].
 */
private const val MIN_IMAGE_HEIGHT = .45f

/*
 * The image never covers more than this share of the available area. Vehicles with readouts on
 * both sides are limited by the width first on phones; this keeps a vehicle whose readouts are all
 * on one side (more width left for the image) from growing much bigger than the others.
 */
private const val MAX_IMAGE_AREA = .5f
private val READOUT_GAP = 8.dp
private val SCREEN_MARGIN = 4.dp

/** An outline reaches the image's top or bottom at most, this keeps it [SCREEN_MARGIN] off the screen's */
private val VERTICAL_MARGIN = OUTLINE_OUTSET + SCREEN_MARGIN

/**
 * Widest pressure line of a readout in this unit, up to the 150 psi settings limit, see [TyreStat]
 * and [com.masselis.tpmsadvanced.data.vehicle.model.Pressure.string]
 */
private val PressureUnit.widestReadout: String
    get() = when (this) {
        KILO_PASCAL -> "1034 ${string()}*"
        BAR -> "8.88 ${string()}*"
        PSI -> "88.8 ${string()}*"
    }

/** Widest plausible detail lines of a readout, see [TyreStat] */
private val WIDEST_DETAILS = listOf("188°F", "188°C", "88 hours", "99+ days")

/**
 * This widest line with every digit in place of its digits, and the locale's decimal separator, as
 * readouts are formatted: digits aren't all as wide in every font, nor a comma as a period
 */
private val String.withEveryDigit: List<String>
    get() = DecimalFormatSymbols.getInstance().decimalSeparator.let { separator ->
        ('0'..'9').map { digit -> map { if (it.isDigit()) digit else it }.joinToString("").replace('.', separator) }
    }

/** Height of a tyre as a fraction of the image height, its width follows TYRE_ASPECT_RATIO */
private const val TYRE_HEIGHT = .165f

/*
 * The car with a spare's image is cropped to its drawing: [SPARE_CAR_CROP_HEIGHT] of the canvas the
 * others are drawn on, from [SPARE_CAR_CROP_TOP], its full width. Its positions are measured on
 * that canvas and mapped to the cropped image by [spareCarY], its tyres as tall as the others'.
 */
private const val SPARE_CAR_CROP_TOP = 88f / 1386f
private const val SPARE_CAR_CROP_HEIGHT = 1212f / 1386f
private const val SPARE_CAR_IMAGE_RATIO = 625f / 1212f
private const val SPARE_CAR_TYRE_HEIGHT = TYRE_HEIGHT / SPARE_CAR_CROP_HEIGHT

private fun spareCarY(canvasY: Float): Float = (canvasY - SPARE_CAR_CROP_TOP) / SPARE_CAR_CROP_HEIGHT

/** Half the height of a spare's tyre drawn across, as a fraction of the image height */
private const val SPARE_HALF_HEIGHT = SPARE_CAR_TYRE_HEIGHT * TYRE_ASPECT_RATIO / 2f

/** Where the spare is, behind the car, and the bottom of its tyre drawn across, see [CarWithSpare] */
private const val SPARE_CANVAS_Y = .905f
private val SPARE_Y = spareCarY(SPARE_CANVAS_Y)
private val SPARE_BOTTOM = SPARE_Y + SPARE_HALF_HEIGHT

/** Width of the vehicle's image over its height */
private val Kind.imageRatio: Float
    get() = when (this) {
        Kind.CAR_WITH_SPARE -> SPARE_CAR_IMAGE_RATIO
        Kind.MONOWHEEL -> MONOWHEEL_IMAGE_RATIO
        else -> IMAGE_RATIO
    }

/** Height of a tyre as a fraction of the image height */
private val Kind.tyreHeight: Float
    get() = when (this) {
        Kind.CAR_WITH_SPARE -> SPARE_CAR_TYRE_HEIGHT
        Kind.MONOWHEEL -> MONOWHEEL_TYRE_HEIGHT
        else -> TYRE_HEIGHT
    }

/** A tyre's width over its height, a monowheel's is narrower */
private val Kind.tyreRatio: Float
    get() = if (this == Kind.MONOWHEEL) MONOWHEEL_TYRE_RATIO else TYRE_ASPECT_RATIO

/** Between the spare's tyre and its readout, under it */
private val SPARE_READOUT_GAP = 4.dp

/** Between the rear right readout and the spare's, beside it, see [Vehicle]'s spareBeside */
private val SPARE_BESIDE_GAP = 24.dp

/** How far the line leading to the spare's readout beside keeps from the other readouts */
private val SPARE_LINE_CLEARANCE = 6.dp



/** A monowheel's tyre is drawn much taller and narrower than the others, its width following [MONOWHEEL_TYRE_RATIO] */
private const val MONOWHEEL_TYRE_HEIGHT = .726f
private const val MONOWHEEL_TYRE_RATIO = 11.2f / 52f

/** Its image is cropped to its drawing, a vehicle with no length */
private const val MONOWHEEL_IMAGE_RATIO = 625f / 720f

/**
 * How narrow its image is, 1 for the tall ones. A vehicle looks fine filling the screen's height when
 * it's tall, too large when it's as wide as it's tall: [MAX_IMAGE_AREA] and [MIN_IMAGE_HEIGHT] shrink
 * with this, the minimum keeping the image as wide as the tall ones'.
 */
private val Kind.tallness: Float
    get() = (IMAGE_RATIO / imageRatio).coerceAtMost(1f)

/*
 * Without the image, see [FitsText]'s dropsImage, the tyres are thin strips as tall as a
 * readout's basic lines, [STRIP_RATIO] as wide, at the image's heights in a box as tall as the
 * screen allows, which spreads the front and rear readouts apart. It's only as wide as the strips
 * and [STRIP_TRACK] between the left and right ones, the readouts sit against them.
 */
private const val STRIP_RATIO = .2f

/**
 * Without the image, between the centers of a vehicle's left and right strips, as a share of their
 * height: a strip's width between them
 */
private const val STRIP_TRACK = STRIP_RATIO * 2

/** Without the image, between a strip and its readout: wider than [READOUT_GAP], a strip is thin */
private val STRIP_READOUT_GAP = 12.dp

/**
 * Without the image, room under the spare's strip for this many of a readout's basic lines: the
 * box takes the height that's left, extra lines turned on in the settings would go past the bottom
 */
private const val SPARE_STRIP_LINES = 2

/** Without the image, the box's middle, as a share of its height, where its tyres gather */
private const val MIDDLE = .5f

/** Where the front and rear tyres are, as fractions of the image height, of a vehicle with both */
@Suppress("MagicNumber")
private val CAR_AXLES = .217f to .783f

@Suppress("MagicNumber")
private val SPARE_CAR_AXLES = spareCarY(.241f) to spareCarY(.761f)

@Suppress("MagicNumber")
private val MOTORCYCLE_AXLES = .0865f to .805f

@Suppress("MagicNumber")
private val TADPOLE_AXLES = .1005f to .845f

@Suppress("MagicNumber")
private val DELTA_AXLES = .0865f to .835f

/** Distance between the centers of a vehicle's outermost tyres, as a fraction of the image width */
private const val CAR_TRACK = .74f
private const val CAR_WITH_SPARE_TRACK = .748f
private const val TRAILER_TRACK = .86f
private const val TADPOLE_FRONT_TRACK = .58f

/**
 * Width of a body at an axle, as a fraction of the image width, where it reaches past the tyres
 * (the car's mirrors and wheel arches) or the image's edge (the delta's drawing has a margin): its
 * readouts sit against the body there, the gap to it is what's seen
 */
private const val CAR_FRONT_BODY = .91f
private const val CAR_REAR_BODY = .92f
private const val DELTA_REAR_BODY = .886f

/** The tadpole's mirrors, past its front tyres, just behind them */
private const val TADPOLE_FRONT_BODY = .818f

/**
 * How far inside the image's edge the readouts' tyres or body reach, as a fraction of the image
 * width. The readouts sit against them, not against the image's edge: the image grows by as much,
 * so the outlines reach [SCREEN_MARGIN] from the screen edges. The others' readouts sit against
 * the image.
 */
private val Kind.readoutInset: Float
    get() = when (this) {
        Kind.CAR -> CAR_REAR_BODY
        Kind.DELTA_THREE_WHEELER -> DELTA_REAR_BODY
        Kind.CAR_WITH_SPARE -> CAR_WITH_SPARE_TRACK + tyreHeight * TYRE_ASPECT_RATIO / imageRatio
        Kind.SINGLE_AXLE_TRAILER -> TRAILER_TRACK + tyreHeight * TYRE_ASPECT_RATIO / imageRatio
        Kind.TADPOLE_THREE_WHEELER -> TADPOLE_FRONT_BODY
        Kind.MOTORCYCLE, Kind.MONOWHEEL -> 1f
    }
        .let { span -> (1 - span) / 2 }
        .coerceAtLeast(0f)

/**
 * The current vehicle. Tapping a location without a sensor assigns it one by [scanQrCode],
 * [scanBluetooth] or the sensor detected there, tapping near one with a sensor magnifies its
 * reading, see [Magnifiable].
 */
@Composable
public fun CurrentVehicle(
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    /** Placed over the vehicle where it covers none of its readings, see [ClearOfReadouts] */
    overlay: @Composable () -> Unit = {},
    scanQrCode: (Location) -> Unit = {},
    scanBluetooth: (Location) -> Unit = {},
    /**
     * The top bar's, drawn with the vehicle, over it or beside it, whichever leaves the vehicle the
     * most room, see [VehicleWithTopBar]
     */
    navigationIcon: @Composable () -> Unit = {},
    title: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val component = LocalVehicleComponent.current
    // Another vehicle picked, the screen starts over with it rather than recomposing: what it
    // collects would keep the previous vehicle's values for a few frames, its size and place with
    // them
    key(component.vehicle.uuid) {
        val bounds = remember { VehicleBounds() }
        Magnifiable(modifier) { reports ->
            CompositionLocalProvider(LocalVehicleBounds provides bounds) {
                VehicleWithTopBar(
                    sizing = rememberVehicleSizing(component, isManaging = false),
                    navigationIcon = navigationIcon,
                    title = title,
                    actions = actions,
                    vehicle = { corners ->
                        Vehicle(
                            component = component,
                            snackbarHostState = snackbarHostState,
                            // Where its middle is, for the overlay to go there when it fits. From its
                            // position: it has no size, and the bounds of nothing are at the
                            // window's corner
                            center = { centered ->
                                Box(centered.onGloballyPositioned { bounds.middle = it.positionInWindow() })
                            },
                            taps = TyreTaps(
                                isManaging = false,
                                scanQrCode = scanQrCode,
                                scanBluetooth = scanBluetooth,
                                onTyrePositioned = reports.onTyrePositioned,
                                onOutlinePositioned = reports.onOutlinePositioned,
                            ),
                            corners = corners,
                        )
                    },
                    // Fills the magnifier's box, its top bar is where the magnifier finds it
                    modifier = Modifier.fillMaxSize(),
                    onBarPositioned = { rects ->
                        reports.onBarPositioned(rects)
                        bounds.bar = rects
                    },
                )
            }
            ClearOfReadouts(
                bounds = bounds,
                isSingleAxle = component.vehicle.kind in listOf(Kind.MONOWHEEL, Kind.SINGLE_AXLE_TRAILER),
                modifier = Modifier.fillMaxSize(),
                content = overlay,
            )
        }
    }
}

@Suppress("MaxLineLength", "CyclomaticComplexMethod")
@Composable
public fun Vehicle(
    component: VehicleComponent,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    /** Placed over the vehicle, between its axles or in the middle of a single axle one */
    center: @Composable (Modifier) -> Unit = {},
    taps: TyreTaps = TyreTaps(),
    /**
     * The widths of the top bar's corners beside the vehicle, at its start then its end, see
     * [VehicleWithTopBar]. The vehicle's top keeps clear of them, centered between them, and a
     * spare's readout goes beside the rear right one, under the end corner when there's room.
     */
    corners: Pair<Dp, Dp>? = null,
) {
    KeepScreenOn()
    // The readouts' text size setting, which the text is fitted from
    val settings = viewModel { TyreDisplaySettingsViewModel() }
    val textScale by settings.readoutTextScale.collectAsState()
    // The sizes of the debug lines readouts show, see TyreStat, its ID's and its flags'
    val debugLines = listOfNotNull(
        DEBUG_ID_LINE.takeIf { settings.showSensorId.collectAsState().value },
        DEBUG_FLAGS_LINE.takeIf { settings.showSensorFlags.collectAsState().value },
    ).takeIf { settings.debugOptionsInUse.collectAsState().value }.orEmpty()
    // Between the rows of tyres without the image: the silence button, clear of their readouts
    val silenceButtonRoom = with(LocalDensity.current) { SILENCE_BUTTON_HEIGHT.toDp() } + CLEARANCE * 2
    BoxWithConstraints(modifier) {
        FitsText(
            maxWidth, maxHeight, corners, taps.isManaging,
            modifier = Modifier.fillMaxSize(),
            textScale = textScale,
            // Managing them, each is in its outline
            separates = taps.isManaging.not(),
            // Where the text set doesn't fit beside the image, the image gives up its room. Not
            // beside the top bar: there, height is what's short, which strips save no more of.
            dropsImage = corners == null,
        ) {
            val isWithoutImage = isFittedWithoutImage()
            // From the readouts' fitted text: the image takes the room their text leaves it, the
            // larger the less text, see FitsText, which doesn't show it until that text is fitted
            val fittedDensity = rememberFittedTextDensity()
            val sizing = rememberVehicleSizing(component, taps.isManaging, fittedDensity, isWithoutImage)
            val tallestReadoutHeight = rememberBasicReadoutHeight(fittedDensity, MOST_DETAIL_LINES, debugLines)
            val readoutSlotWidth = sizing.readoutSlotWidth
            val basicReadoutHeight = sizing.basicReadoutHeight
            val readoutWidth = sizing.readoutWidth
            val readoutSides = sizing.readoutSides
            val spareRoom = sizing.spareRoom(corners)
            val imageHeight = sizing.imageHeight(maxWidth, maxHeight, corners)
            // How far the spare's readout goes past the image's bottom
            val spareOverflow = spareRoom
                ?.minus(maxHeight * imageHeight * (1 - sizing.spareBottom))
                ?.coerceAtLeast(0.dp)
                ?: 0.dp
            // Centers the image and its readouts together when readouts are only on one side
            val fill = Modifier
                .fillMaxSize()
                .offset(
                    x = listOfNotNull(
                        readoutWidth.takeIf { LEFT in readoutSides },
                        readoutWidth.takeIf { RIGHT in readoutSides }?.unaryMinus(),
                        // Between the corners
                        corners?.let { (start, end) -> start - end },
                    ).fold(0.dp, Dp::plus) / 2,
                    // Up by half of what the spare's readout adds, it's centered with the image
                    y = -spareOverflow / 2,
                )
            VehicleLayout(component.vehicle.kind, imageHeight, snackbarHostState, center, taps, readoutSlotWidth, basicReadoutHeight, isWithoutImage, maxHeight * imageHeight, tallestReadoutHeight, silenceButtonRoom).run {
                when (kind) {
                    Kind.CAR -> Car(fill)
                    Kind.SINGLE_AXLE_TRAILER -> SingleAxleTrailer(fill)
                    Kind.MOTORCYCLE -> Motorcycle(fill)
                    Kind.TADPOLE_THREE_WHEELER -> TadpoleThreadWheeler(fill)
                    Kind.DELTA_THREE_WHEELER -> DeltaThreeWheeler(fill)
                    Kind.CAR_WITH_SPARE -> CarWithSpare(corners != null, fill)
                    Kind.MONOWHEEL -> Monowheel(fill)
                }
            }
        }
    }
}

/** What sizes a vehicle's image and its readouts, see [Vehicle] */
internal class VehicleSizing(
    private val kind: Kind,
    /** Every readout as wide, so the outlines around them are too */
    val readoutSlotWidth: Dp,
    /** A readout's usual pressure, temperature and time since update */
    val basicReadoutHeight: Dp,
    /** Outlines only show around locations to tap, see TyreTapArea */
    private val isOutlined: Boolean,
    /** Its tyres as strips, without the image, see [STRIP_RATIO] */
    private val isWithoutImage: Boolean = false,
) {
    private val outset = OUTLINE_OUTSET.takeIf { isOutlined } ?: 0.dp

    /** The outline reaches past the readout, it must stay off the screen's edge too */
    val readoutWidth: Dp = readoutSlotWidth + (STRIP_READOUT_GAP.takeIf { isWithoutImage } ?: READOUT_GAP) + outset

    /** The spare's readout is under the image or beside the rear right one, not next to its tyre */
    val readoutSides: Set<SensorLocation.Side> = kind.locations.minus(Location.Spare).map { it.readoutSide }.toSet()

    private val hasSpare = Location.Spare in kind.locations

    /**
     * The spare's readout under its tyre, as tall as its usual pressure, temperature and time since
     * update, and its outline's edge. Extra lines turned on in the settings go past the bottom,
     * there's room for them while the screen is taller than wide, where the width decides of the
     * image's height.
     */
    fun spareRoom(corners: Pair<Dp, Dp>?): Dp? = (
        SPARE_READOUT_GAP + OUTLINE_OUTSET + (
            basicReadoutHeight.takeIf { isWithoutImage.not() }
                // From the rear strips' middle, see spareBottom: the rest of them, then the
                // spare's strip under them, see CarWithSpare
                ?: (basicReadoutHeight * SPARE_STRIP_LINES + basicReadoutHeight / 2 + READOUT_GAP + basicReadoutHeight * STRIP_RATIO)
            )
        )
        .takeIf { hasSpare && corners == null }

    /** Where the spare's drawing ends, as a share of the image's height, or the rear strips' middle without it */
    val spareBottom: Float = SPARE_CAR_AXLES.second.takeIf { isWithoutImage } ?: SPARE_BOTTOM

    /** Past the rear right readout, the spare's readout beside it, always framed, see TyreTapArea's title */
    private val spareBesideWidth: Dp = (SPARE_BESIDE_GAP + readoutSlotWidth + OUTLINE_OUTSET)
        .takeIf { hasSpare }
        ?: 0.dp

    /**
     * The image's height, as a share of [maxHeight], in a box this size. Down to [atLeast] when
     * the width is short, which lets the readouts go past the box's sides. Without the image, the
     * box its strips are in takes all the height, see [STRIP_RATIO].
     */
    fun imageHeight(
        maxWidth: Dp,
        maxHeight: Dp,
        /** See [Vehicle]'s */
        corners: Pair<Dp, Dp>?,
        atLeast: Float = MIN_IMAGE_HEIGHT,
        maxArea: Float = MAX_IMAGE_AREA * kind.tallness,
    ): Float {
        val (start, end) = corners ?: (0.dp to 0.dp)
        // Between the corners, where the vehicle's top is
        val between = maxWidth - start - end
        return between
            .minus(readoutWidth * readoutSides.size)
            .minus(SCREEN_MARGIN * 2)
            .div(1 - kind.readoutInset * readoutSides.size)
            .div(maxHeight * kind.imageRatio)
            // Its rear, the spare's readout past the rear right one, can go under the end corner:
            // the image's tyres span half as much as what's left from the middle between the
            // corners to the window's end
            .coerceAtMost(
                corners
                    ?.takeIf { hasSpare }
                    ?.let {
                        (maxWidth - start - between / 2 - readoutWidth - spareBesideWidth - SCREEN_MARGIN)
                            .times(2)
                            .div(1 - kind.readoutInset * readoutSides.size)
                            .div(maxHeight * kind.imageRatio)
                    }
                    ?: Float.MAX_VALUE
            )
            // (imageHeight * maxHeight)² * imageRatio <= MAX_IMAGE_AREA * between * maxHeight
            .coerceAtMost(sqrt(maxArea * between.value.coerceAtLeast(0f) / (kind.imageRatio * maxHeight.value)))
            .coerceAtLeast(atLeast * kind.tallness)
            .let { withImage -> withImage.takeIf { isWithoutImage.not() } ?: Float.MAX_VALUE }
            // Down to the spare's readout rather than to the image's bottom, see Vehicle's offset
            .coerceAtMost(
                spareRoom(corners)
                    ?.let { (maxHeight - VERTICAL_MARGIN * 2 - it) / (maxHeight * spareBottom) }
                    ?: ((maxHeight - VERTICAL_MARGIN * 2) / maxHeight)
            )
            // Without the image, never collapsed by a spare's readout taller than what's left:
            // overflowing, the text's fitted smaller
            .let { height ->
                height.takeIf { isWithoutImage.not() }
                    ?: height.coerceAtLeast((basicReadoutHeight + OUTLINE_OUTSET * 2) * 2 / maxHeight)
            }
    }
}

/**
 * Sizes [component]'s vehicle as its settings and the text size have it, its text measured with
 * [density], see [VehicleSizing]
 */
@Composable
internal fun rememberVehicleSizing(
    component: VehicleComponent,
    isManaging: Boolean,
    density: Density = LocalDensity.current,
    /** See [VehicleSizing]'s */
    isWithoutImage: Boolean = false,
): VehicleSizing {
    val settings = component.viewModel(component.key()) { it.VehicleSettingsViewModel() }
    val pressureUnit by settings.pressureUnit.collectAsState()
    // Without any outline, the readouts need no room for them and the image grows by as much
    val isOutlined = isManaging || settings.isFullyAssigned.collectAsState().value.not()
    val readoutSlotWidth = rememberWidestReadoutWidth(pressureUnit, isOutlined, density)
        .plus(OUTLINE_PADDING.takeIf { isOutlined } ?: 0.dp)
    val basicReadoutHeight = rememberBasicReadoutHeight(density)
    return remember(component.vehicle.kind, readoutSlotWidth, basicReadoutHeight, isOutlined, isWithoutImage) {
        VehicleSizing(component.vehicle.kind, readoutSlotWidth, basicReadoutHeight, isOutlined, isWithoutImage)
    }
}

/**
 * What tapping the vehicle's locations does. While [isManaging], see [ManageSensors], every
 * location is outlined and its readout keeps to its pressure, temperature and time since update.
 * [startMove] starts moving a location's sensor, then [move] picks where it goes.
 */
@Suppress("LongParameterList")
public class TyreTaps internal constructor(
    internal val isManaging: Boolean = false,
    internal val scanQrCode: (Location) -> Unit = {},
    internal val scanBluetooth: (Location) -> Unit = {},
    internal val move: TyreMove? = null,
    internal val startMove: (Location) -> Unit = {},
    /** Opens the calibration of the sensor with this id */
    internal val calibrate: (Int) -> Unit = {},
    /** Opens the history of the sensor with this id */
    internal val history: (Int) -> Unit = {},
    /** A vehicle with a single location has nowhere to move a sensor to */
    internal val canMove: Boolean = true,
    /** Where each location's tyre is in the window, to draw over the vehicle */
    internal val onTyrePositioned: ((Location, Rect) -> Unit)? = null,
    /** Where each location's outline is in the window, for what's drawn over the vehicle to avoid it */
    internal val onOutlinePositioned: ((Location, Rect) -> Unit)? = null,
)

private fun Modifier.reportBounds(location: Location, taps: TyreTaps) = taps
    .onTyrePositioned
    ?.let { report -> onGloballyPositioned { report(location, it.boundsInWindow()) } }
    ?: this

/**
 * A sensor moving, [onTap] picking where it goes among the locations it [canTap]. Along [chain] on
 * its vehicle, or from another vehicle without one, see [MoveSensorToVehicle].
 */
internal class TyreMove(
    val chain: MoveChain?,
    private val isTappable: (Location) -> Boolean,
    val onTap: (Location) -> Unit,
) {
    /** Along [chain] on a vehicle with [all] these locations */
    constructor(chain: MoveChain, all: Collection<Location>, onTap: (Location) -> Unit) :
        this(chain, { chain.canTap(it, all) }, onTap)

    fun canTap(location: Location): Boolean = isTappable(location)
}

/**
 * Spans [tyre] and its [readout], whichever side of the tyre the readout of [location] is on, and
 * the readout's height: the whole image, see [outlineCenteredOn]
 */
private fun ConstrainScope.around(
    tyre: ConstrainedLayoutReference,
    readout: ConstrainedLayoutReference,
    location: Location,
) {
    top.linkTo(readout.top)
    bottom.linkTo(readout.bottom)
    when (location.readoutSide) {
        LEFT -> {
            start.linkTo(readout.start)
            end.linkTo(tyre.end)
        }

        RIGHT -> {
            start.linkTo(tyre.start)
            end.linkTo(readout.end)
        }
    }
    width = Dimension.fillToConstraints
    height = Dimension.fillToConstraints
}

/**
 * Given the image's height, as tall as a tyre or [minHeight] for a basic readout, and placed like
 * [verticallyCenteredOn] places the readout: centered on [y], pushed back inside the image when it
 * would overflow, so it stays around the readout wherever it's moved
 */
private fun Modifier.outlineCenteredOn(
    y: Float,
    minHeight: Dp,
    tyreHeight: Float,
    bottomAt: Float? = null,
) = layout { measurable, constraints ->
    val height = (constraints.maxHeight * tyreHeight)
        .roundToInt()
        .coerceAtLeast(minHeight.roundToPx())
        .coerceAtMost(constraints.maxHeight)
    val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
    layout(placeable.width, constraints.maxHeight) {
        placeable.place(
            x = 0,
            y = (outlineCenter(constraints.maxHeight, y, height, bottomAt) - height / 2f)
                .roundToInt()
                .coerceIn(0, constraints.maxHeight - height)
        )
    }
}

/**
 * Where an outline [height] tall is centered in an image [imageHeight] tall: on [y], or higher if
 * its bottom would go past [bottomAt], both fractions of the image height
 */
private fun outlineCenter(imageHeight: Int, y: Float, height: Int, bottomAt: Float?): Float =
    (imageHeight * y).let { center ->
        bottomAt?.let { center.coerceAtMost(imageHeight * it - height / 2f) } ?: center
    }

/** Side of the image the readout of this location sits on, see the layouts below */
internal val Location.readoutSide: SensorLocation.Side
    get() = when (this) {
        is Location.Axle, Location.Spare, Location.Single -> RIGHT
        is Location.Wheel -> location.side
        is Location.Side -> side
    }

/**
 * Height of a [TyreStat] showing its pressure and [detailLines] under it, measured with [density]:
 * by default only its temperature and time since update
 */
@Composable
private fun rememberBasicReadoutHeight(
    density: Density,
    detailLines: Int = 2,
    /** The font sizes of the small lines under them, see [DEBUG_ID_LINE] */
    smallLines: List<TextUnit> = emptyList(),
): Dp {
    val measurer = rememberTextMeasurer()
    val pressureStyle = LocalTextStyle.current.copy(fontWeight = FontWeight.SemiBold)
    return remember(measurer, pressureStyle, density, detailLines, smallLines) {
        measurer.measure("0", pressureStyle, density = density).size.height
            .plus(measurer.measure("0", pressureStyle.copy(fontSize = 16.sp), density = density).size.height * detailLines)
            .plus(
                smallLines.sumOf { fontSize ->
                    measurer.measure("0", pressureStyle.copy(fontSize = fontSize, lineHeight = 1.5.em), density = density).size.height
                }
            )
            .let { with(density) { it.toDp() } }
    }
}

/**
 * The most lines under a [TyreStat]'s pressure outside the debug options: its temperature, time
 * since update, leak and battery
 */
private const val MOST_DETAIL_LINES = 4

/** The font size of a [TyreStat]'s sensor ID line, a debug option, its line 1.5 times as tall */
private val DEBUG_ID_LINE = 9.sp

/** The font size of a [TyreStat]'s status byte line, a debug option, counted once */
private val DEBUG_FLAGS_LINE = 11.sp

/**
 * Width of the widest line a [TyreReadout] can show, with the current font and [density]'s font scale. Only a
 * location without a sensor, outlined, shows what it shows instead ([isOutlined]).
 */
@Composable
internal fun rememberWidestReadoutWidth(
    pressureUnit: PressureUnit,
    isOutlined: Boolean,
    density: Density = LocalDensity.current,
): Dp {
    val measurer = rememberTextMeasurer()
    val pressureStyle = LocalTextStyle.current.copy(fontWeight = FontWeight.SemiBold)
    val systemDensity = LocalDensity.current
    val tapTo = stringResource(CommonR.string.tap_to_first_line)
    // Each style's widest line, found once at the system's size: glyphs keep their proportions at
    // any size, so only these are measured again while FitsText tries smaller ones
    val widestLines = remember(measurer, pressureStyle, systemDensity, pressureUnit, isOutlined, tapTo) {
        listOfNotNull(
            pressureStyle to pressureUnit.widestReadout.withEveryDigit,
            pressureStyle.copy(fontSize = 16.sp) to WIDEST_DETAILS.flatMap { it.withEveryDigit },
            // What a location without a sensor shows instead, see TyreReadout
            (pressureStyle.copy(fontSize = 20.sp) to listOf(tapTo)).takeIf { isOutlined },
        ).map { (style, lines) ->
            style to lines.maxBy { measurer.measure(it, style, density = systemDensity).size.width }
        }
    }
    return remember(measurer, widestLines, density) {
        widestLines
            .maxOf { (style, line) -> measurer.measure(line, style, density = density).size.width }
            .let { with(density) { it.toDp() } }
    }
}

/**
 * Takes the whole height it's given and places its content centered on [y] (0..1) of that height,
 * pushed back inside when it would overflow. Given the image's height, it keeps a readout next to
 * its tyre without ever going above or below the image.
 */
private fun Modifier.verticallyCenteredOn(
    y: Float,
    /**
     * The outline's around it, its minimum height and bottom, see [outlineCenteredOn]: centered
     * with it, wherever it's raised to or pushed back inside the image. Only while it's drawn, see
     * isOutlined: a readout without one is centered on its tyre.
     */
    outline: Pair<Dp, Float?>? = null,
    tyreHeight: Float,
    /**
     * A height (0..1) it keeps this far above, rather than the image's bottom: a readout taller
     * than its outline, like one with debug lines, would otherwise grow past it
     */
    keepAbove: Pair<Float, Dp>? = null,
) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0))
    val center = outline
        ?.let { (minHeight, bottomAt) ->
            (constraints.maxHeight * tyreHeight)
                .roundToInt()
                .coerceAtLeast(minHeight.roundToPx())
                .coerceAtMost(constraints.maxHeight)
                .let { height ->
                    (outlineCenter(constraints.maxHeight, y, height, bottomAt) - height / 2f)
                        .coerceIn(0f, (constraints.maxHeight - height).toFloat())
                        .plus(height / 2f)
                }
        }
        ?: (constraints.maxHeight * y)
    // The image's bottom, or higher to keep above what's under it
    val bottom = keepAbove
        ?.let { (above, gap) -> (constraints.maxHeight * above - gap.toPx()).roundToInt() }
        ?: constraints.maxHeight
    layout(placeable.width, constraints.maxHeight) {
        placeable.place(
            x = 0,
            y = (center - placeable.height / 2f)
                .roundToInt()
                .coerceIn(0, (bottom - placeable.height).coerceAtLeast(0))
        )
    }
}

/**
 * Moves its content to the vertical middle of the window rather than of the space it's given,
 * which the top bar pushes down
 */
@Composable
private fun Modifier.windowCenteredVertically(): Modifier {
    val windowHeight = LocalWindowInfo.current.containerSize.height
    var shift by remember { mutableIntStateOf(0) }
    return this
        // Before the offset, where it would be without it
        .onGloballyPositioned {
            shift = (windowHeight / 2f - it.positionInWindow().y - it.size.height / 2f).roundToInt()
        }
        .offset { IntOffset(0, shift) }
}

/**
 * What [Vehicle] lays [kind]'s image and locations out with, see the layouts below. Each places its
 * locations with [TyreAt].
 */
@Suppress("LongParameterList")
private class VehicleLayout(
    val kind: Kind,
    val imageHeight: Float,
    val snackbarHostState: SnackbarHostState,
    /** See [Vehicle]'s */
    val center: @Composable (Modifier) -> Unit,
    val taps: TyreTaps,
    val readoutSlotWidth: Dp,
    val basicReadoutHeight: Dp,
    /** Its tyres as strips in an empty box, see [STRIP_RATIO] */
    val isWithoutImage: Boolean,
    /** The image's height, or the box's */
    val boxHeight: Dp,
    /** A readout's with every line it can show, see [MOST_DETAIL_LINES], the debug ones if shown */
    val tallestReadoutHeight: Dp,
    /** Without the image, between the tallest readouts of front and rear tyres, see [axles] */
    val rowGap: Dp,
) {
    /** Without the image, a strip's height and width, see [STRIP_RATIO] */
    private val stripHeight: Dp = basicReadoutHeight
    private val stripWidth: Dp = stripHeight * STRIP_RATIO

    /**
     * Without the image, the box's width: the strips, and between the left and right ones. As wide
     * with a single track, its strips in the middle, as far from their readouts as from its start.
     */
    private val boxWidth: Dp = stripWidth + stripHeight * STRIP_TRACK

    /** A tyre's height as a share of the image's, 0 for a strip: what's centered on it is as tall as a readout's basic lines */
    val tyreShare: Float = 0f.takeIf { isWithoutImage } ?: kind.tyreHeight

    /**
     * The spare's tyre drawn across as a span, see [ImageSpan], or its strip laid across, as wide
     * as the box: it would reach under the rear readouts otherwise
     */
    val spareAcrossSpan: Float = 1f.takeIf { isWithoutImage } ?: (SPARE_CAR_TYRE_HEIGHT / SPARE_CAR_IMAGE_RATIO)

    /** The spare's tyre's width over its height, see [spareAcrossSpan] */
    val spareTyreRatio: Float = (boxWidth / stripWidth).takeIf { isWithoutImage } ?: kind.tyreRatio

    /** [withImage], or without it, the span between the strips' centers, at the box's edges */
    fun trackSpan(withImage: Float): Float = withImage
        .takeIf { isWithoutImage.not() }
        ?: (1 - stripWidth / boxWidth)

    /**
     * Where the front and rear tyres are on the image, [withImage], or without it, around the
     * box's middle, the tallest readouts [rowGap] apart: the ends of a drawing leave a gap between them that's no use without it. Each
     * strip is then in the middle of its readout's tallest.
     */
    fun axles(withImage: Pair<Float, Float>): Pair<Float, Float> = withImage
        .takeIf { isWithoutImage.not() }
        ?: ((tallestReadoutHeight + rowGap) / boxHeight / 2)
            .coerceAtMost(MIDDLE)
            .let { half -> (MIDDLE - half) to (MIDDLE + half) }

    /** What readouts sit against: the image's [body], or without it, the [box]'s edges, the strips' */
    fun against(body: ConstrainedLayoutReference, box: ConstrainedLayoutReference): ConstrainedLayoutReference =
        body.takeIf { isWithoutImage.not() } ?: box

    /** The image, or without it an empty box, which places everything else */
    @Composable
    fun ConstraintLayoutScope.VehicleImage(
        ref: ConstrainedLayoutReference,
        @DrawableRes id: Int,
        contentDescription: String,
    ) {
        Modifier
            .run { if (isWithoutImage) this else aspectRatio(kind.imageRatio) }
            .constrainAs(ref) {
                centerTo(parent)
                height = Dimension.percent(imageHeight)
                if (isWithoutImage) width = Dimension.value(boxWidth)
            }
            .let { placed ->
                // Only its middle, across its width: the box reaches the screen's top and bottom,
                // what's placed clear of the vehicle goes by its readouts, see ClearOfReadouts. Not
                // empty, which would be reported at the window's corner.
                if (isWithoutImage) Box(placed) { Box(Modifier.align(Alignment.Center).fillMaxWidth().height(1.dp).reportsImage()) }
                else Image(
                    bitmap = ImageBitmap.imageResource(id = id),
                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onBackground),
                    contentDescription = contentDescription,
                    modifier = placed.reportsImage(),
                )
            }
    }

    /**
     * Invisible box centered like the image and spanning [span] of its width, its edges anchor what
     * sits at `(1 - span) / 2` and `(1 + span) / 2` of the image width: wheel centers or the outline.
     * Without the image, of the box's width.
     */
    @Composable
    fun ConstraintLayoutScope.ImageSpan(ref: ConstrainedLayoutReference, span: Float) {
        Box(
            Modifier
                .run { if (isWithoutImage) this else aspectRatio(span * kind.imageRatio) }
                .constrainAs(ref) {
                    centerTo(parent)
                    height = Dimension.percent(imageHeight)
                    if (isWithoutImage) width = Dimension.value(boxWidth * span)
                }
        )
    }

    /** Anchor at [y] (0..1) of the image height */
    fun ConstraintLayoutScope.imageGuideline(y: Float): HorizontalAnchor =
        createGuidelineFromTop((1f - imageHeight) / 2f + imageHeight * y)

    /** A tyre's size, or a strip's, [across] the vehicle for the spare */
    fun ConstrainScope.tyreSize(across: Boolean = false) {
        if (isWithoutImage) {
            height = Dimension.value(stripWidth.takeIf { across } ?: stripHeight)
            width = Dimension.value(boxWidth.takeIf { across } ?: stripWidth)
        } else {
            height = Dimension.percent(imageHeight * kind.tyreHeight)
            width = Dimension.ratio("${kind.tyreRatio}:1")
        }
    }

    /** The [location]'s tyre, readout and tap area, placed by these modifiers, tapped as [taps] has it */
    @Composable
    fun TyreParts(
        location: Location,
        tyre: Modifier,
        readout: Modifier,
        tapArea: Modifier,
        tapAreaTitle: String? = null,
        /** The tyre's width over its height, a strip's laid across for the spare */
        tyreRatio: Float = STRIP_RATIO.takeIf { isWithoutImage } ?: kind.tyreRatio,
    ) {
        Tyre(
            location = location,
            snackbarHostState = snackbarHostState,
            blinks = taps.isManaging.not(),
            aspectRatio = tyreRatio,
            modifier = tyre.reportBounds(location, taps)
        )
        TyreReadout(
            location = location,
            isBasic = taps.isManaging,
            modifier = readout
        )
        TyreTapArea(
            location = location,
            isManaging = taps.isManaging,
            scanQrCode = taps.scanQrCode,
            scanBluetooth = taps.scanBluetooth,
            move = taps.move,
            startMove = taps.startMove,
            calibrate = taps.calibrate,
            history = taps.history,
            canMove = taps.canMove,
            onOutlinePositioned = taps.onOutlinePositioned,
            title = tapAreaTitle,
            modifier = tapArea,
        )
    }

    /**
     * The [location]'s tyre centered on [y] (0..1) of the image height, its readout beside it and
     * its tap area around them.
     *
     * Never restarted or skipped on its own: the references and the guideline it creates are only
     * the same as before when it's composed with the rest of the ConstraintLayout's content, which
     * starts counting them over.
     */
    @NonRestartableComposable
    @Composable
    fun ConstraintLayoutScope.TyreAt(
        vehicleImage: ConstrainedLayoutReference,
        location: Location,
        y: Float,
        /** An [ImageSpan] the tyre is centered on the edge of, on its readout's side. In the image's middle without one. */
        track: ConstrainedLayoutReference? = null,
        /** What the readout sits against, on its side, its tyre without one */
        readoutAgainst: ConstrainedLayoutReference? = null,
        /** See [outlineCenteredOn]'s bottomAt */
        outlineBottom: Float? = null,
        /** See [verticallyCenteredOn]'s */
        keepAbove: Pair<Float, Dp>? = null,
        /** The readout's, for what's placed from it */
        readout: ConstrainedLayoutReference = createRef(),
    ) {
        val (tyre, tapArea) = createRefs()
        val axle = imageGuideline(y)
        TyreParts(
            location = location,
            tyre = Modifier
                .constrainAs(tyre) {
                    track
                        ?.let { centerAround(if (location.readoutSide == LEFT) it.start else it.end) }
                        ?: centerHorizontallyTo(vehicleImage)
                    if (isWithoutImage.not()) {
                        centerAround(axle)
                        tyreSize()
                    } else {
                        // Given the box's height, placed like its outline: pushed back inside the
                        // box, which reaches the screen's top and bottom, rather than past it
                        top.linkTo(vehicleImage.top)
                        bottom.linkTo(vehicleImage.bottom)
                        height = Dimension.fillToConstraints
                        width = Dimension.value(stripWidth)
                    }
                }
                .run { if (isWithoutImage) outlineCenteredOn(y, stripHeight, 0f, bottomAt = outlineBottom) else this },
            readout = Modifier
                .constrainAs(readout) {
                    top.linkTo(vehicleImage.top)
                    bottom.linkTo(vehicleImage.bottom)
                    height = Dimension.fillToConstraints
                    width = Dimension.value(readoutSlotWidth)
                    val gap = STRIP_READOUT_GAP.takeIf { isWithoutImage } ?: READOUT_GAP
                    (readoutAgainst ?: tyre).let { against ->
                        when (location.readoutSide) {
                            LEFT -> end.linkTo(against.start, gap)
                            RIGHT -> start.linkTo(against.end, gap)
                        }
                    }
                }
                .verticallyCenteredOn(
                    y,
                    (basicReadoutHeight to outlineBottom).takeIf { location.isOutlined(taps.isManaging) },
                    tyreShare,
                    keepAbove,
                ),
            tapArea = Modifier
                .constrainAs(tapArea) { around(tyre, readout, location) }
                .outlineCenteredOn(y, basicReadoutHeight, tyreShare, bottomAt = outlineBottom),
        )
    }

    /** [center], last so it's over everything else, on [y] (0..1) of the image height. Not restartable, see [TyreAt]. */
    @NonRestartableComposable
    @Composable
    fun ConstraintLayoutScope.CenterAt(vehicleImage: ConstrainedLayoutReference, y: Float) {
        createRef().also { ref ->
            val middle = imageGuideline(y)
            center(
                Modifier.constrainAs(ref) {
                    centerHorizontallyTo(vehicleImage)
                    centerAround(middle)
                }
            )
        }
    }
}

@Composable
private fun VehicleLayout.Car(modifier: Modifier = Modifier) {
    ConstraintLayout(modifier = modifier) {
        val (vehicleImage, track, frontBody, rearBody) = createRefs()
        VehicleImage(vehicleImage, R.drawable.schema_car_top_view, stringResource(CommonR.string.image_of_your_car))
        ImageSpan(track, trackSpan(CAR_TRACK))
        // The body reaches past the tyres, the readouts sit against it
        ImageSpan(frontBody, CAR_FRONT_BODY)
        ImageSpan(rearBody, CAR_REAR_BODY)
        val (frontY, rearY) = axles(CAR_AXLES)
        TyreAt(vehicleImage, Location.Wheel(FRONT_LEFT), frontY, track, against(frontBody, vehicleImage))
        TyreAt(vehicleImage, Location.Wheel(FRONT_RIGHT), frontY, track, against(frontBody, vehicleImage))
        TyreAt(vehicleImage, Location.Wheel(REAR_LEFT), rearY, track, against(rearBody, vehicleImage))
        TyreAt(vehicleImage, Location.Wheel(REAR_RIGHT), rearY, track, against(rearBody, vehicleImage))
        CenterAt(vehicleImage, (frontY + rearY) / 2)
    }
}

@Composable
private fun VehicleLayout.CarWithSpare(
    spareBeside: Boolean,
    modifier: Modifier = Modifier,
) {
    // Beside, the spare's outline is around all its readout's lines, extra ones turned on in the
    // settings included, as the readout measures them
    var spareReadoutHeight by remember { mutableIntStateOf(0) }
    val spareOutlineHeight = with(LocalDensity.current) { spareReadoutHeight.toDp() }
        .takeIf { spareBeside }
        ?.coerceAtLeast(basicReadoutHeight)
        ?: basicReadoutHeight
    ConstraintLayout(modifier = modifier) {
        val (vehicleImage, track, rearRightStats) = createRefs()
        VehicleImage(vehicleImage, R.drawable.schema_car_with_spare_top_view, stringResource(CommonR.string.image_of_your_car))
        ImageSpan(track, trackSpan(CAR_WITH_SPARE_TRACK))
        // Beside, only with the image, see Vehicle's dropsImage
        val (frontY, rearY) = SPARE_CAR_AXLES
        // The rear outlines grow up from their tyres' bottom rather than both ways, they'd reach
        // the spare's otherwise. Strips are as tall as the outlines.
        val rearBottom = (rearY + SPARE_CAR_TYRE_HEIGHT / 2).takeIf { isWithoutImage.not() }
        val spareTyreShare = 0f.takeIf { isWithoutImage } ?: SPARE_CAR_TYRE_HEIGHT
        // Beside, the spare's line runs under the rear readouts, which keep above it, both alike
        val spareLine = (SPARE_Y to SPARE_LINE_CLEARANCE).takeIf { spareBeside }
        TyreAt(vehicleImage, Location.Wheel(FRONT_LEFT), frontY, track)
        TyreAt(vehicleImage, Location.Wheel(FRONT_RIGHT), frontY, track)
        TyreAt(vehicleImage, Location.Wheel(REAR_LEFT), rearY, track, outlineBottom = rearBottom, keepAbove = spareLine)
        TyreAt(
            vehicleImage,
            Location.Wheel(REAR_RIGHT),
            rearY,
            track,
            outlineBottom = rearBottom,
            keepAbove = spareLine,
            readout = rearRightStats,
        )
        // Lying flat behind the car, its tyre is drawn across
        val (spare, spareSpan, spareStats, spareTap) = createRefs()
        ImageSpan(spareSpan, .34f)
        // Beside, a line leads from the spare to under its readout's frame, then up to it
        if (spareBeside) createRefs().let { (tyreSpan, line, lineClearance) ->
            // As wide as the spare's tyre drawn across
            ImageSpan(tyreSpan, spareAcrossSpan)
            val color = MaterialTheme.colorScheme.onBackground
            Canvas(
                Modifier.constrainAs(line) {
                    start.linkTo(tyreSpan.end)
                    end.linkTo(spareStats.end)
                    top.linkTo(vehicleImage.top)
                    bottom.linkTo(vehicleImage.bottom)
                    width = Dimension.fillToConstraints
                    height = Dimension.fillToConstraints
                }
            ) {
                // As tall as the image, it places the frame as outlineCenteredOn does
                val imageHeightPx = size.height.roundToInt()
                val frameBottom = (imageHeightPx * spareTyreShare)
                    .roundToInt()
                    .coerceAtLeast(spareOutlineHeight.roundToPx())
                    .coerceAtMost(imageHeightPx)
                    .let { height ->
                        (outlineCenter(imageHeightPx, rearY, height, rearBottom) - height / 2f)
                            .roundToInt()
                            .coerceIn(0, imageHeightPx - height)
                            .plus(height)
                    }
                    .plus(OUTLINE_OUTSET.toPx())
                val turn = Offset(size.width - readoutSlotWidth.toPx() / 2, size.height * SPARE_Y)
                val stroke = FRAME_WIDTH.toPx()
                drawLine(color, Offset(0f, turn.y), turn, stroke)
                drawLine(color, turn, Offset(turn.x, frameBottom), stroke)
            }
            // Where it runs across, under the rear right readout, which keeps above it. Should the
            // readout be too tall for that, the text's fitted to keep it clear, see FitsText.
            val lineY = imageGuideline(SPARE_Y)
            Box(
                Modifier
                    .constrainAs(lineClearance) {
                        start.linkTo(tyreSpan.end)
                        end.linkTo(spareStats.end)
                        centerAround(lineY)
                        width = Dimension.fillToConstraints
                        height = Dimension.value(SPARE_LINE_CLEARANCE * 2)
                    }
                    .fitsText(Location.Spare, TextFitPart.LINE)
            )
        }
        val spareAxle = imageGuideline(SPARE_Y)
        // Drawn across, the spare's tyre is as tall as a tyre is wide
        val spareTop = imageGuideline(SPARE_Y - SPARE_HALF_HEIGHT)
        val spareBottom = imageGuideline(SPARE_BOTTOM)
        // A strip's under the rear ones, rather than where the spare's drawn
        val rearAxle = imageGuideline(rearY)
        TyreParts(
            location = Location.Spare,
            // A strip's laid across rather than turned, its outline and readout go by its bounds
            tyre = Modifier
                .constrainAs(spare) {
                    centerHorizontallyTo(vehicleImage)
                    if (isWithoutImage) top.linkTo(rearAxle, basicReadoutHeight / 2 + READOUT_GAP)
                    else centerAround(spareAxle)
                    tyreSize(across = true)
                }
                .run { if (isWithoutImage) this else rotate(90f) },
            tyreRatio = spareTyreRatio,
            // Under the spare, past the bottom of the image, see spareRoom, or beside the rear right
            // one, as high
            readout = if (spareBeside) Modifier
                .constrainAs(spareStats) {
                    top.linkTo(vehicleImage.top)
                    bottom.linkTo(vehicleImage.bottom)
                    height = Dimension.fillToConstraints
                    width = Dimension.value(readoutSlotWidth)
                    start.linkTo(rearRightStats.end, SPARE_BESIDE_GAP)
                }
                .verticallyCenteredOn(rearY, spareOutlineHeight to rearBottom, spareTyreShare)
                // Inside the centering, the readout's own height
                .onSizeChanged { spareReadoutHeight = it.height }
            else Modifier.constrainAs(spareStats) {
                if (isWithoutImage) top.linkTo(spare.bottom, SPARE_READOUT_GAP)
                else top.linkTo(spareBottom, SPARE_READOUT_GAP)
                centerHorizontallyTo(vehicleImage)
                width = Dimension.value(readoutSlotWidth)
            },
            // Around its readings beside, as tall as the rear right one's. Otherwise around the
            // spare as drawn across, rather than its tyre's upright layout, and its readings
            // under it.
            tapArea = if (spareBeside) Modifier
                .constrainAs(spareTap) {
                    top.linkTo(spareStats.top)
                    bottom.linkTo(spareStats.bottom)
                    start.linkTo(spareStats.start)
                    end.linkTo(spareStats.end)
                    width = Dimension.fillToConstraints
                    height = Dimension.fillToConstraints
                }
                .outlineCenteredOn(rearY, spareOutlineHeight, spareTyreShare, bottomAt = rearBottom)
            else Modifier.constrainAs(spareTap) {
                if (isWithoutImage) top.linkTo(spare.top) else top.linkTo(spareTop)
                bottom.linkTo(spareStats.bottom)
                start.linkTo(spareStats.start)
                end.linkTo(spareStats.end)
                width = Dimension.fillToConstraints
                height = Dimension.fillToConstraints
            },
            tapAreaTitle = stringResource(CommonR.string.spare).takeIf { spareBeside },
        )
        CenterAt(vehicleImage, (frontY + rearY) / 2)
    }
}

@Composable
private fun VehicleLayout.Monowheel(modifier: Modifier = Modifier) {
    ConstraintLayout(modifier = modifier) {
        val vehicleImage = createRef()
        VehicleImage(vehicleImage, R.drawable.schema_monowheel_top_view, stringResource(CommonR.string.image_of_your_monowheel))
        // Its readout past the foot rests
        TyreAt(vehicleImage, Location.Single, .51f, readoutAgainst = vehicleImage)
        // Above the wheel rather than over it
        CenterAt(vehicleImage, 0f)
    }
}

@Composable
private fun VehicleLayout.SingleAxleTrailer(modifier: Modifier = Modifier) {
    ConstraintLayout(modifier = modifier) {
        val (vehicleImage, track) = createRefs()
        VehicleImage(vehicleImage, R.drawable.schema_single_axle_trailer_top_view, stringResource(CommonR.string.image_of_your_trailer))
        ImageSpan(track, trackSpan(TRAILER_TRACK))
        // Without the image, in the middle, rather than where the drawing has it
        val axleY = MIDDLE.takeIf { isWithoutImage } ?: .686f
        TyreAt(vehicleImage, Location.Side(LEFT), axleY, track)
        TyreAt(vehicleImage, Location.Side(RIGHT), axleY, track)
        // Last, over everything else
        createRef().also { ref ->
            center(
                Modifier
                    .constrainAs(ref) {
                        centerHorizontallyTo(vehicleImage)
                        centerVerticallyTo(vehicleImage)
                    }
                    .windowCenteredVertically()
            )
        }
    }
}

@Composable
private fun VehicleLayout.Motorcycle(modifier: Modifier = Modifier) {
    ConstraintLayout(modifier = modifier) {
        val vehicleImage = createRef()
        VehicleImage(vehicleImage, R.drawable.schema_motorcycle_top_view, stringResource(CommonR.string.image_of_your_motorcycle))
        val (frontY, rearY) = axles(MOTORCYCLE_AXLES)
        TyreAt(vehicleImage, Location.Axle(FRONT), frontY, readoutAgainst = vehicleImage)
        TyreAt(vehicleImage, Location.Axle(REAR), rearY, readoutAgainst = vehicleImage)
        CenterAt(vehicleImage, (frontY + rearY) / 2)
    }
}

@Composable
private fun VehicleLayout.TadpoleThreadWheeler(modifier: Modifier = Modifier) {
    ConstraintLayout(modifier = modifier) {
        val (vehicleImage, frontTrack, frontBody) = createRefs()
        VehicleImage(vehicleImage, R.drawable.schema_tadpole_three_wheeler_top_view, stringResource(CommonR.string.image_of_your_three_wheeler))
        ImageSpan(frontTrack, trackSpan(TADPOLE_FRONT_TRACK))
        // The front readouts sit against the mirrors, which they'd reach otherwise as they grow
        ImageSpan(frontBody, TADPOLE_FRONT_BODY)
        val (frontY, rearY) = axles(TADPOLE_AXLES)
        TyreAt(vehicleImage, Location.Wheel(FRONT_LEFT), frontY, frontTrack, against(frontBody, vehicleImage))
        TyreAt(vehicleImage, Location.Wheel(FRONT_RIGHT), frontY, frontTrack, against(frontBody, vehicleImage))
        // Lined up with the front right one
        TyreAt(vehicleImage, Location.Axle(REAR), rearY, readoutAgainst = against(frontBody, vehicleImage))
        CenterAt(vehicleImage, (frontY + rearY) / 2)
    }
}

@Composable
private fun VehicleLayout.DeltaThreeWheeler(modifier: Modifier = Modifier) {
    ConstraintLayout(modifier = modifier) {
        val (vehicleImage, rearTrack, rearBody) = createRefs()
        VehicleImage(vehicleImage, R.drawable.schema_delta_three_wheeler_top_view, stringResource(CommonR.string.image_of_your_three_wheeler))
        ImageSpan(rearTrack, trackSpan(.713f))
        // The image has a margin past the body, the rear readouts sit against the body
        ImageSpan(rearBody, DELTA_REAR_BODY)
        val (frontY, rearY) = axles(DELTA_AXLES)
        // Lined up with the rear right one
        TyreAt(vehicleImage, Location.Axle(FRONT), frontY, readoutAgainst = against(rearBody, vehicleImage))
        TyreAt(vehicleImage, Location.Wheel(REAR_LEFT), rearY, rearTrack, against(rearBody, vehicleImage))
        TyreAt(vehicleImage, Location.Wheel(REAR_RIGHT), rearY, rearTrack, against(rearBody, vehicleImage))
        CenterAt(vehicleImage, (frontY + rearY) / 2)
    }
}
