package com.androgent.nova.models

import com.androgent.nova.inference.PerformanceProfile
import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceCapabilityDetectorTest {
    @Test
    fun recommendsAppropriatePerformanceProfileByRam() {
        assertEquals(PerformanceProfile.LOW_MEMORY, DeviceCapabilityDetector.recommendProfile(3072L))
        assertEquals(PerformanceProfile.LOW_MEMORY, DeviceCapabilityDetector.recommendProfile(4096L))
        assertEquals(PerformanceProfile.BALANCED, DeviceCapabilityDetector.recommendProfile(6144L))
        assertEquals(PerformanceProfile.BALANCED, DeviceCapabilityDetector.recommendProfile(8192L))
        assertEquals(PerformanceProfile.HIGH_PERFORMANCE, DeviceCapabilityDetector.recommendProfile(12288L))
    }
}
