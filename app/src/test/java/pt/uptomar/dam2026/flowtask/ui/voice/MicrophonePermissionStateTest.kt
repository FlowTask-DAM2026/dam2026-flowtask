package pt.uptomar.dam2026.flowtask.ui.voice

import org.junit.Assert.assertEquals
import org.junit.Test

/** Issue 5.3 (#36): transições puras do estado da permissão `RECORD_AUDIO`. */
class MicrophonePermissionStateTest {

    @Test
    fun `initial state shows explanation before asking when permission is missing`() {
        assertEquals(
            MicrophonePermissionState.NEEDS_EXPLANATION,
            resolveInitialMicrophonePermissionState(hasPermission = false),
        )
    }

    @Test
    fun `initial state transitions to granted when permission was enabled in system settings`() {
        assertEquals(
            MicrophonePermissionState.GRANTED,
            resolveInitialMicrophonePermissionState(
                hasPermission = true,
                previousState = MicrophonePermissionState.DENIED_PERMANENTLY,
            ),
        )
    }

    @Test
    fun `resume without permission keeps denial recovery guidance`() {
        assertEquals(
            MicrophonePermissionState.DENIED_CAN_RETRY,
            resolveInitialMicrophonePermissionState(
                hasPermission = false,
                previousState = MicrophonePermissionState.DENIED_CAN_RETRY,
            ),
        )
        assertEquals(
            MicrophonePermissionState.DENIED_PERMANENTLY,
            resolveInitialMicrophonePermissionState(
                hasPermission = false,
                previousState = MicrophonePermissionState.DENIED_PERMANENTLY,
            ),
        )
    }

    @Test
    fun `permission dialog result distinguishes grant temporary denial and permanent block`() {
        assertEquals(
            MicrophonePermissionState.GRANTED,
            resolveMicrophonePermissionResult(granted = true, shouldShowRationale = false),
        )
        assertEquals(
            MicrophonePermissionState.DENIED_CAN_RETRY,
            resolveMicrophonePermissionResult(granted = false, shouldShowRationale = true),
        )
        assertEquals(
            MicrophonePermissionState.DENIED_PERMANENTLY,
            resolveMicrophonePermissionResult(granted = false, shouldShowRationale = false),
        )
    }
}
