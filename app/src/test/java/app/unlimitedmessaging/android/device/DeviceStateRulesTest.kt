package app.unlimitedmessaging.android.device

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceStateRulesTest {
    private val base = DeviceSnapshot(
        batteryPercent = 64,
        charging = false,
        network = "wifi",
        batteryOptimized = true,
        backgroundRestricted = false,
        bootedAtMillis = 1_700_000_000_000,
    )

    @Test
    fun `battery counts by steps of 10, every percent at 5 and below`() {
        assertEquals(60, DeviceStateRules.batteryStep(64))
        assertEquals(10, DeviceStateRules.batteryStep(19))
        assertEquals(4, DeviceStateRules.batteryStep(4))
    }

    @Test
    fun `nothing was sent yet, so everything is a change`() {
        assertTrue(DeviceStateRules.changed(null, base))
    }

    @Test
    fun `a percent within the same step is not worth a call`() {
        assertFalse(DeviceStateRules.changed(base, base.copy(batteryPercent = 61)))
        assertTrue(DeviceStateRules.changed(base, base.copy(batteryPercent = 59)))
    }

    @Test
    fun `every percent counts once the battery is almost empty`() {
        val low = base.copy(batteryPercent = 5)
        assertTrue(DeviceStateRules.changed(low, low.copy(batteryPercent = 4)))
    }

    @Test
    fun `charger, network and battery settings changes are sent`() {
        assertTrue(DeviceStateRules.changed(base, base.copy(charging = true)))
        assertTrue(DeviceStateRules.changed(base, base.copy(network = "cellular")))
        assertTrue(DeviceStateRules.changed(base, base.copy(batteryOptimized = false)))
    }

    @Test
    fun `boot time drift is ignored, a reboot is not`() {
        assertFalse(DeviceStateRules.changed(base, base.copy(bootedAtMillis = base.bootedAtMillis + 30)))
        assertTrue(DeviceStateRules.changed(base, base.copy(bootedAtMillis = base.bootedAtMillis + 3_600_000)))
    }
}
