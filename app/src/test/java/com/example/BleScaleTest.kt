package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.scale.AcaiaProtocolAdapter
import com.example.data.scale.BleScalePermissions
import com.example.data.scale.BookooProtocolAdapter
import com.example.data.scale.DecentProtocolAdapter
import com.example.data.scale.DiscoveredGattService
import com.example.data.scale.DiscoveredScale
import com.example.data.scale.FelicitaProtocolAdapter
import com.example.data.scale.ScaleAutomationSettings
import com.example.data.scale.ScaleConnectionState
import com.example.data.scale.ScaleProtocol
import com.example.data.scale.ScaleProtocolRegistry
import com.example.data.scale.ScaleTelemetry
import com.example.data.scale.ScaleTelemetryProcessor
import com.example.data.scale.ScaleUuids
import com.example.data.scale.StandardWeightScaleAdapter
import com.example.data.scale.TimemoreProtocolAdapter
import com.example.ui.BrewStopwatchState
import com.example.ui.CoffeeViewModel
import com.example.ui.StopwatchBrewType
import com.example.ui.dialogs.BrewStopwatchDialog
import com.example.ui.dialogs.ScalePickerDialog
import com.example.ui.theme.CoffeeLogTheme
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BleScaleTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Application

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("coffee_scale_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun acaiaCodecParsesPositiveNegativeAndTare() {
        val adapter = AcaiaProtocolAdapter()
        val packet = byteArrayOf(
            0xEF.toByte(), 0xDD.toByte(), 0x0C, 0x07, 0x05,
            0xB8.toByte(), 0x00, 0x00, 0x00, 0x01, 0x00
        )
        val telemetry = adapter.parseNotification(packet)
        assertNotNull(telemetry)
        assertEquals(18.4, telemetry!!.weightGrams, 0.01)
        assertTrue(telemetry.isStable)

        val negPacket = byteArrayOf(
            0xEF.toByte(), 0xDD.toByte(), 0x0C, 0x07, 0x05,
            0x7D, 0x00, 0x00, 0x00, 0x01, 0x03
        )
        val negTelemetry = adapter.parseNotification(negPacket)
        assertNotNull(negTelemetry)
        assertEquals(-12.5, negTelemetry!!.weightGrams, 0.01)
        assertFalse(negTelemetry.isStable)

        assertArrayEquals(
            byteArrayOf(0xEF.toByte(), 0xDD.toByte(), 0x04, 0x00, 0x00, 0x00),
            adapter.tareCommand()
        )
    }

    @Test
    fun decentCodecParsesStableUnstableAndTare() {
        val adapter = DecentProtocolAdapter()
        val stable = adapter.parseNotification(
            byteArrayOf(0x03, 0xCE.toByte(), 0x07, 0x94.toByte(), 0x00, 0x00, 0x5E)
        )
        assertNotNull(stable)
        assertEquals(194.0, stable!!.weightGrams, 0.01)
        assertTrue(stable.isStable)

        val neg = adapter.parseNotification(
            byteArrayOf(0x03, 0xCA.toByte(), 0xFF.toByte(), 0xF6.toByte(), 0x00, 0x00, 0x00)
        )
        assertNotNull(neg)
        assertEquals(-1.0, neg!!.weightGrams, 0.01)
        assertFalse(neg.isStable)

        assertArrayEquals(
            byteArrayOf(0x03, 0x0F, 0x00, 0x00, 0x00, 0x01, 0x0D),
            adapter.tareCommand()
        )
    }

    @Test
    fun timemoreFelicitaBookooAndStandardWssCodecsParseCorrectly() {
        val timemore = TimemoreProtocolAdapter()
        val tmParsed = timemore.parseNotification(
            byteArrayOf(0xA5.toByte(), 0x5A, 0x00, 0x04, 0xFA.toByte(), 0x00, 85, 0x01)
        )
        assertNotNull(tmParsed)
        assertEquals(25.0, tmParsed!!.weightGrams, 0.01)
        assertEquals(85, tmParsed.batteryPercent)

        val felicita = FelicitaProtocolAdapter()
        val fParsed = felicita.parseNotification("+0036.8 g BAT:92".toByteArray(Charsets.US_ASCII))
        assertNotNull(fParsed)
        assertEquals(36.8, fParsed!!.weightGrams, 0.01)
        assertEquals(92, fParsed.batteryPercent)
        assertEquals("T", String(felicita.tareCommand(), Charsets.US_ASCII))

        val bookoo = BookooProtocolAdapter()
        val bkParsed = bookoo.parseNotification(
            byteArrayOf(0x03, 0x0B, 0x00, 0x00, 0x00, 0x01, 0x2B, 0x00, 0x0E, 0x29, 0x00, 0x00, 0x00, 77)
        )
        assertNotNull(bkParsed)
        assertEquals(36.25, bkParsed!!.weightGrams, 0.01)
        assertEquals(77, bkParsed.batteryPercent)

        val wss = StandardWeightScaleAdapter()
        val wssParsed = wss.parseNotification(byteArrayOf(0x00, 0x28, 0x00))
        assertNotNull(wssParsed)
        assertEquals(200.0, wssParsed!!.weightGrams, 0.01)
    }

    @Test
    fun protocolRegistryDisambiguatesSharedServicesAndPermissionsByApiLevel() {
        val decentSvc = listOf(
            DiscoveredGattService(ScaleUuids.FFF0_SERVICE, listOf(ScaleUuids.FFF1_CHAR, ScaleUuids.FFF4_CHAR))
        )
        val timemoreSvc = listOf(
            DiscoveredGattService(ScaleUuids.FFF0_SERVICE, listOf(ScaleUuids.FFF1_CHAR, ScaleUuids.FFF2_CHAR))
        )
        val uartSvc = listOf(
            DiscoveredGattService(ScaleUuids.UART_SERVICE, listOf(ScaleUuids.UART_NOTIFY, ScaleUuids.UART_WRITE))
        )

        assertEquals(ScaleProtocol.DECENT, ScaleProtocolRegistry.matchFromDiscoveredServices("Decent Scale", decentSvc)?.protocol)
        assertEquals(ScaleProtocol.TIMEMORE, ScaleProtocolRegistry.matchFromDiscoveredServices("BLACK MIRROR", timemoreSvc)?.protocol)
        assertEquals(ScaleProtocol.ACAIA, ScaleProtocolRegistry.matchFromDiscoveredServices("LUNAR-AB12", uartSvc)?.protocol)
        assertEquals(ScaleProtocol.FELICITA, ScaleProtocolRegistry.matchFromDiscoveredServices("FELICITA-ARC", uartSvc)?.protocol)
        assertNull(ScaleProtocolRegistry.inferProtocolFromScan("Unknown Speaker", emptyList()))

        val api34Perms = BleScalePermissions.requiredPermissions(Build.VERSION_CODES.UPSIDE_DOWN_CAKE).toSet()
        assertEquals(setOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT), api34Perms)

        val api30Perms = BleScalePermissions.requiredPermissions(Build.VERSION_CODES.R).toSet()
        assertEquals(setOf(Manifest.permission.ACCESS_FINE_LOCATION), api30Perms)
    }

    @Test
    fun processorComputesSmoothedFlowResetsOnTareAndDebouncesAutoStartAndAutoStop() {
        val processor = ScaleTelemetryProcessor()
        val settings = ScaleAutomationSettings(autoStartOnFlow = true, autoStopOnTargetYield = true)

        // Cup placement (+165g jump in one step) must NOT trigger Auto-Start
        assertFalse(processor.process(ScaleTelemetry(0.0, timestampMs = 100L), settings, false, 0L, 36.0).shouldAutoStart)
        assertFalse(processor.process(ScaleTelemetry(165.0, timestampMs = 200L), settings, false, 0L, 36.0).shouldAutoStart)

        // Tare resets buffer and baseline cleanly
        processor.onTare()
        assertFalse(processor.process(ScaleTelemetry(0.0, timestampMs = 500L), settings, false, 0L, 36.0).shouldAutoStart)

        // Transient noise spike (0.6g -> 0.1g) does not trigger Auto-Start
        assertFalse(processor.process(ScaleTelemetry(0.6, timestampMs = 600L), settings, false, 0L, 36.0).shouldAutoStart)
        assertFalse(processor.process(ScaleTelemetry(0.1, timestampMs = 700L), settings, false, 0L, 36.0).shouldAutoStart)

        // Sustained drip rise (0.7g -> 1.2g) triggers Auto-Start on second consecutive packet
        assertFalse(processor.process(ScaleTelemetry(0.7, timestampMs = 900L), settings, false, 0L, 36.0).shouldAutoStart)
        val started = processor.process(ScaleTelemetry(1.2, timestampMs = 1100L), settings, false, 0L, 36.0)
        assertTrue(started.shouldAutoStart)

        // Sustained flow (~2.0 g/s over 1s window) produces smoothed positive flowRateGramsPerSec
        val midFlow = processor.process(ScaleTelemetry(3.2, timestampMs = 2100L), settings, true, 1_000L, 36.0)
        assertTrue(midFlow.telemetry.flowRateGramsPerSec in 1.2..2.8)

        // Reaching target yield before 5s elapsed does NOT auto-stop
        val earlyTarget = processor.process(ScaleTelemetry(36.0, isStable = true, timestampMs = 3500L), settings, true, 2_500L, 36.0)
        assertFalse(earlyTarget.shouldAutoStop)

        // Settling at target yield >= 1s after 5s elapsed triggers Auto-Stop exactly once
        val reach = processor.process(ScaleTelemetry(36.0, isStable = true, timestampMs = 18_000L), settings, true, 18_000L, 36.0)
        assertFalse(reach.shouldAutoStop)
        val stopNow = processor.process(ScaleTelemetry(36.1, isStable = true, timestampMs = 19_200L), settings, true, 19_200L, 36.0)
        assertTrue(stopNow.shouldAutoStop)

        // Resuming manually after Auto-Stop will not immediately re-stop
        val resumed = processor.process(ScaleTelemetry(36.4, isStable = true, timestampMs = 20_500L), settings, true, 20_500L, 36.0)
        assertFalse(resumed.shouldAutoStop)
    }

    @Test
    fun espressoAutoStartFirstDripYieldSyncAndNonDestructiveBleDisconnectWorkEndToEnd() {
        val vm = CoffeeViewModel(context)
        vm.setStopwatchBrewType(StopwatchBrewType.ESPRESSO)
        vm.updateStopwatchYieldGrams("36")
        vm.toggleScaleAutoStart()
        vm.toggleScaleAutoStop()
        assertTrue(vm.scaleAutomationState.value.autoStartOnFlow)
        assertTrue(vm.scaleAutomationState.value.autoStopOnTargetYield)

        fun emitScale(weight: Double, ts: Long, stable: Boolean = false) {
            vm.scaleController.setScaleStateForTest(
                ScaleConnectionState.Connected(
                    deviceName = "LUNAR-PRO",
                    address = "11:22:33:44:55:66",
                    protocol = ScaleProtocol.ACAIA,
                    telemetry = ScaleTelemetry(weightGrams = weight, isStable = stable, timestampMs = ts)
                )
            )
        }

        // Baseline + sustained first drip -> starts stopwatch & marks first drip automatically
        emitScale(0.0, 1_000L)
        emitScale(0.6, 1_150L)
        assertFalse(vm.stopwatchState.value.isRunning)
        emitScale(1.1, 1_300L)
        assertTrue(vm.stopwatchState.value.isRunning)
        assertNotNull(vm.stopwatchState.value.espressoFirstDripMs)
        assertEquals("1.1", vm.stopwatchState.value.espressoActualYieldGrams)

        // Live extraction updates flow rate and actual espresso yield over continuous scale ticks
        emitScale(2.5, 2_000L)
        emitScale(15.0, 9_200L)
        emitScale(18.6, 10_000L)
        assertEquals("18.6", vm.stopwatchState.value.espressoActualYieldGrams)
        val liveTelemetry = (vm.scaleState.value as ScaleConnectionState.Connected).telemetry
        assertTrue(liveTelemetry.flowRateGramsPerSec > 0.0)

        // Advance past min 5s & settle at target 36g -> Auto-Stop pauses stopwatch cleanly
        vm.advanceStopwatchTimeForTest(22_000L)
        emitScale(36.0, 22_000L, stable = true)
        assertTrue(vm.stopwatchState.value.isRunning)
        emitScale(36.2, 23_200L, stable = true)
        assertFalse(vm.stopwatchState.value.isRunning)
        assertEquals("36.2", vm.stopwatchState.value.espressoActualYieldGrams)

        // Manual edit while stopped must not be clobbered by subsequent telemetry
        vm.updateStopwatchActualYieldGrams("35.8")
        emitScale(0.0, 24_000L, stable = true)
        assertEquals("35.8", vm.stopwatchState.value.espressoActualYieldGrams)

        // Brew mode sync & non-destructive BLE disconnect preserve timer and captured water weight
        vm.resetStopwatch()
        vm.setStopwatchBrewType(StopwatchBrewType.V60)
        vm.toggleStopwatchRunning()
        vm.advanceStopwatchTimeForTest(12_000L)
        emitScale(48.5, 30_000L)
        assertEquals("48.5", vm.stopwatchState.value.brewActualYieldMl)

        vm.disconnectScale()
        assertTrue(vm.scaleState.value is ScaleConnectionState.Disconnected)
        assertTrue(vm.stopwatchState.value.isRunning)
        assertTrue(vm.stopwatchState.value.elapsedMs >= 12_000L)
        assertEquals("48.5", vm.stopwatchState.value.brewActualYieldMl)
    }

    @Test
    fun stopwatchScaleHudShowsLiveWeightTareAndDisconnectAndPickerListsScales() {
        Shadows.shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE, true)
        Shadows.shadowOf(context).grantPermissions(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT
        )

        var scaleState by mutableStateOf<ScaleConnectionState>(
            ScaleConnectionState.Disconnected(rememberedName = "LUNAR-01", rememberedAddress = "AA:BB:CC:DD:EE:01")
        )
        var automationState by mutableStateOf(ScaleAutomationSettings())
        var tareClicks = 0
        var disconnectClicks = 0
        var connectedTarget: Pair<String, String>? = null

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                BrewStopwatchDialog(
                    state = BrewStopwatchState(),
                    allCoffees = emptyList(),
                    onToggleRunning = {},
                    onReset = {},
                    onSelectMode = {},
                    onSelectBrewType = {},
                    onSetPourCount = {},
                    onUpdateStageWaterMl = { _, _ -> },
                    onSelectActiveStage = {},
                    onAdvancePourStage = {},
                    onRemovePourSplit = {},
                    onMarkFirstDrip = {},
                    onRecordEspressoShot = {},
                    onUpdateDose = {},
                    onUpdateYieldGrams = {},
                    onUpdateTargetTimeSec = {},
                    onUpdateGrindSize = {},
                    onUpdateActualYieldGrams = {},
                    onApplyToRecipe = { _, _ -> },
                    onSaveAsNewRecipe = { _, _, _, _ -> },
                    onSaveAsNewCoffeeWithRecipe = { _, _, _, _, _, _, _, _, _ -> },
                    onDismiss = {},
                    scaleState = scaleState,
                    scaleAutomationState = automationState,
                    isScaleBluetoothEnabled = { true },
                    onStartScaleScan = {
                        scaleState = ScaleConnectionState.Scanning(
                            devices = listOf(
                                DiscoveredScale("AA:BB:CC:DD:EE:02", "TIMEMORE SCALE", -54, ScaleProtocol.TIMEMORE)
                            ),
                            rememberedName = "LUNAR-01",
                            rememberedAddress = "AA:BB:CC:DD:EE:01"
                        )
                    },
                    onConnectScale = { addr, name -> connectedTarget = addr to name },
                    onTareScale = { tareClicks++ },
                    onToggleScaleAutoStart = {
                        automationState = automationState.copy(autoStartOnFlow = !automationState.autoStartOnFlow)
                    },
                    onToggleScaleAutoStop = {
                        automationState = automationState.copy(autoStopOnTargetYield = !automationState.autoStopOnTargetYield)
                    },
                    onDisconnectScale = { disconnectClicks++ }
                )
            }
        }

        // 1. Disconnected shows Connect Bluetooth Scale pill -> tapping opens Scale Picker & lists discovered scales
        composeRule.onNodeWithTag("btn_stopwatch_scale_connect").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_scale_picker").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_reconnect_remembered_scale").assertIsDisplayed()
        composeRule.onNodeWithTag("row_discovered_scale_AA:BB:CC:DD:EE:02").performClick()
        composeRule.waitForIdle()
        assertEquals("AA:BB:CC:DD:EE:02" to "TIMEMORE SCALE", connectedTarget)

        // 2. Connected shows weight, flow rate, Brew stage progress, and Auto-Start / Auto-Stop chips
        scaleState = ScaleConnectionState.Connected(
            deviceName = "TIMEMORE SCALE",
            address = "AA:BB:CC:DD:EE:02",
            protocol = ScaleProtocol.TIMEMORE,
            telemetry = ScaleTelemetry(
                weightGrams = 24.6,
                isStable = false,
                batteryPercent = 88,
                flowRateGramsPerSec = 2.1
            )
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("card_stopwatch_scale_live").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("text_scale_live_weight").assertTextContains("24.6 g")
        composeRule.onNodeWithTag("text_scale_flow_rate").assertTextContains("2.1 g/s")
        composeRule.onNodeWithTag("text_scale_brew_stage_progress").assertTextContains("Bloom · 24.6 / 50 g")
        composeRule.onNodeWithText("88%").assertIsDisplayed()

        composeRule.onNodeWithTag("chip_scale_auto_start").performClick()
        composeRule.onNodeWithTag("chip_scale_auto_stop").performClick()
        composeRule.waitForIdle()
        assertTrue(automationState.autoStartOnFlow)
        assertTrue(automationState.autoStopOnTargetYield)
        composeRule.onNodeWithTag("chip_scale_auto_start").assertTextContains("Auto-Start · Armed")

        composeRule.onNodeWithTag("btn_scale_tare").performClick()
        composeRule.onNodeWithTag("btn_scale_disconnect").performClick()
        assertEquals(1, tareClicks)
        assertEquals(1, disconnectClicks)
    }

    @Test
    fun scalePickerShowsPermissionPromptWhenBlePermissionsDenied() {
        Shadows.shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE, true)
        Shadows.shadowOf(context).denyPermissions(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT
        )

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                ScalePickerDialog(
                    scaleState = ScaleConnectionState.Disconnected(),
                    isBluetoothEnabled = true,
                    onStartScan = {},
                    onStopScan = {},
                    onConnectScale = { _, _ -> },
                    onReconnectRemembered = {},
                    onDisconnectScale = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_grant_ble_permissions").assertIsDisplayed()

        val vm = CoffeeViewModel(context)
        assertTrue(vm.scaleState.value is ScaleConnectionState.Disconnected)
        vm.scaleController.setScaleStateForTest(
            ScaleConnectionState.Connected(
                deviceName = "LUNAR-TEST",
                address = "11:22:33:44:55:66",
                protocol = ScaleProtocol.ACAIA,
                telemetry = ScaleTelemetry(36.2, true)
            )
        )
        assertTrue(vm.scaleState.value is ScaleConnectionState.Connected)
    }
}
