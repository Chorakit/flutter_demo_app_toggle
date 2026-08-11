package com.unks.demoApp

/**
 * Named constants for the V-Guard/V-OS codes VKeyAppProtection.kt checks
 * against — pulled out of inline magic numbers so the meaning is visible
 * at the call site, not just in a comment. Numeric values cross-checked
 * against V-Key's V-OS Client Result Codes Reference Guide
 * (docs/vos_result_codes.json) where the code exists there.
 */
object VkeyErrorCode {
    // BasicThreatInfo.threatClass values delivered via ACTION_SCAN_COMPLETE
    // (a separate taxonomy from the VOS/V-Guard result codes below — not
    // in vos_result_codes.json).
    const val THREAT_ROOT_JAILBREAK = "1000"
    const val THREAT_RATS = "2000"
    const val THREAT_APPLICATION_TAMPERING = "3000"
    const val THREAT_RUNTIME_TAMPERING = "4000"
    const val THREAT_LIBRARIES_TAMPERING = "5000"
    const val THREAT_MALWARE = "6000"

    // sVGuardErrorCode values from VGExceptionHandler.handleException()
    // (V-OS App Protection (Android) Result Codes category)
    const val VGUARD_ERROR_VOS_TRUST_STORAGE_FAILED = "20035"
    const val VGUARD_ERROR_EMULATOR_DETECTED = "20050"

    // V-OS firmwareReturnCode from the VOS_READY broadcast
    // (V-OS Firmware Result Codes category: ANDROID_EMULATOR_DETECTED)
    const val VOS_EMULATOR_DETECTED = -1039
}
