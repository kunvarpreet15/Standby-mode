package com.kunvarpreet.standbymode.core.admin

import androidx.core.view.WindowInsetsControllerCompat
import com.kunvarpreet.standbymode.AppScreen
import com.kunvarpreet.standbymode.core.activation.LaunchSource

/**
 * Action decision evaluated upon entering an auto-activated StandByMode session.
 */
enum class LockActivationDecision {
    /** Execute DevicePolicyManager.lockNow() immediately. */
    EXECUTE_LOCK,

    /** Display user explanation dialog indicating Device Admin must be activated first. */
    SHOW_ADMIN_SETUP_REQUIRED,

    /** Proceed with normal ambient display without attempting a lock. */
    PROCEED_WITHOUT_LOCK
}

/**
 * Pure policy logic governing Device Admin lock requests and immersive fullscreen behavior.
 */
object DeviceAdminPolicy {

    /**
     * Evaluates whether a device lock or explanation dialog should be triggered
     * upon an actual charging notification tap.
     *
     * Rules:
     * 1. Only auto-activated sessions ([LaunchSource.AUTO_ACTIVATED]) are eligible. Manual sessions are unaffected.
     * 2. An unconsumed notification tap lock request ([isNotificationLockRequest] == true) is required.
     * 3. The user preference [isLockPreferenceEnabled] must be true.
     * 4. A lock request must not have already run for the current notification session ([hasExecutedLock] == false).
     * 5. If [isAdminActive] is true, returns [LockActivationDecision.EXECUTE_LOCK].
     * 6. If [isAdminActive] is false, returns [LockActivationDecision.SHOW_ADMIN_SETUP_REQUIRED].
     * 7. Otherwise returns [LockActivationDecision.PROCEED_WITHOUT_LOCK].
     */
    fun evaluateLockDecision(
        isLockPreferenceEnabled: Boolean,
        launchSource: LaunchSource,
        isAdminActive: Boolean,
        hasExecutedLock: Boolean,
        isNotificationLockRequest: Boolean = false
    ): LockActivationDecision {
        if (!isLockPreferenceEnabled ||
            launchSource != LaunchSource.AUTO_ACTIVATED ||
            !isNotificationLockRequest ||
            hasExecutedLock
        ) {
            return LockActivationDecision.PROCEED_WITHOUT_LOCK
        }
        return if (isAdminActive) {
            LockActivationDecision.EXECUTE_LOCK
        } else {
            LockActivationDecision.SHOW_ADMIN_SETUP_REQUIRED
        }
    }

    /**
     * Determines whether the app window should hide system bars (status & navigation).
     *
     * Rules:
     * - Fullscreen is enabled during auto-activated sessions while viewing [AppScreen.CLOCK].
     * - Fullscreen is dismissed (system bars restored) when viewing [AppScreen.SETTINGS] or [AppScreen.ONBOARDING].
     * - A manually opened clock also goes fullscreen while foreground auto-activation conditions hold.
     */
    fun shouldHideSystemBars(
        launchSource: LaunchSource,
        currentScreen: AppScreen,
        foregroundAutoActivation: Boolean = false
    ): Boolean {
        return currentScreen == AppScreen.CLOCK &&
            (launchSource == LaunchSource.AUTO_ACTIVATED || foregroundAutoActivation)
    }

    /**
     * Returns the transient system bars reveal behavior spec for WindowInsetsControllerCompat.
     */
    fun resolveSystemBarsBehavior(): Int {
        return WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
}
