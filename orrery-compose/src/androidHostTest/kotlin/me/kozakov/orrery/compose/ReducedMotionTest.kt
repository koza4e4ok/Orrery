@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.compose

import android.content.Context
import android.provider.Settings
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import me.kozakov.orrery.ExperimentalOrreryApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** ReducedMotionPolicy against the Android "Remove animations" setting (#142). */
@RunWith(AndroidJUnit4::class)
class ReducedMotionTest {
    @get:Rule
    val rule = createComposeRule()

    private fun resolve(policy: ReducedMotionPolicy): Boolean {
        var reduced: Boolean? = null
        rule.setContent { reduced = policy.isReducedMotion() }
        rule.waitForIdle()
        return reduced!!
    }

    private fun setAnimatorScale(scale: Float) {
        val resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
    }

    @Test
    fun followSystemIsOffWithAnimationsEnabled() {
        setAnimatorScale(1f)
        assertFalse(resolve(ReducedMotionPolicy.FollowSystem))
    }

    @Test
    fun followSystemIsOnWhenAnimationsAreRemoved() {
        setAnimatorScale(0f)
        assertTrue(resolve(ReducedMotionPolicy.FollowSystem))
    }

    @Test
    fun followSystemTracksTheSettingWhileComposed() {
        setAnimatorScale(1f)
        var reduced: Boolean? = null
        rule.setContent { reduced = ReducedMotionPolicy.FollowSystem.isReducedMotion() }
        rule.runOnIdle { assertEquals(false, reduced) }

        changeAnimatorScale(0f)
        rule.runOnIdle { assertEquals(true, reduced) }

        changeAnimatorScale(1f)
        rule.runOnIdle { assertEquals(false, reduced) }
    }

    /** Writes the setting and notifies observers, as the system does (Robolectric does not). */
    private fun changeAnimatorScale(scale: Float) {
        rule.runOnUiThread {
            setAnimatorScale(scale)
            ApplicationProvider
                .getApplicationContext<Context>()
                .contentResolver
                .notifyChange(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), null)
        }
    }

    @Test
    fun neverIgnoresRemovedAnimations() {
        setAnimatorScale(0f)
        assertFalse(resolve(ReducedMotionPolicy.Never))
    }

    @Test
    fun alwaysReducesWithAnimationsEnabled() {
        setAnimatorScale(1f)
        assertTrue(resolve(ReducedMotionPolicy.Always))
    }
}
