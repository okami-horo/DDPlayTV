package com.xyoye.common_component.preference

import android.app.Application
import android.content.Context
import androidx.preference.PreferenceManager
import androidx.preference.SwitchPreference
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, application = Application::class)
class MappingPreferenceInteractionTest {
    @Test fun successfulClickPersistsAndReopenedSwitchReadsTheSavedValue() {
        var persisted = false
        val store =
            MappingPreferenceDataStore(
                dataStoreName = "SettingsFixture",
                booleanReaders = mapOf("toggle" to { persisted }),
                booleanWriters = mapOf("toggle" to { value -> persisted = value })
            )
        val preference = attachedPreference(store)
        assertFalse(preference.isChecked)
        preference.click()
        assertTrue(preference.isChecked)
        assertTrue(persisted)
        assertTrue(attachedPreference(store).isChecked)
    }

    @Test fun brokenWriterFailsThePreferenceClickInsteadOfReturningSuccess() {
        val failure = IllegalStateException("broken writer")
        val store =
            MappingPreferenceDataStore(
                dataStoreName = "SettingsFixture",
                booleanReaders = mapOf("toggle" to { false }),
                booleanWriters = mapOf("toggle" to { throw failure })
            )
        val preference = attachedPreference(store)
        assertSame(failure, assertThrows(IllegalStateException::class.java) { preference.click() })
        assertFalse(store.getBoolean("toggle", true))
    }

    @Test fun missingWriterFailsThePreferenceClick() {
        val store = MappingPreferenceDataStore("SettingsFixture", booleanReaders = mapOf("toggle" to { false }))
        val preference = attachedPreference(store)
        assertThrows(UnsupportedOperationException::class.java) { preference.click() }
    }

    private fun attachedPreference(store: MappingPreferenceDataStore): ClickableSwitch {
        val context = RuntimeEnvironment.getApplication()
        val screen = PreferenceManager(context).createPreferenceScreen(context)
        return ClickableSwitch(context).apply {
            key = "toggle"
            preferenceDataStore = store
            screen.addPreference(this)
        }
    }

    private class ClickableSwitch(
        context: Context
    ) : SwitchPreference(context) {
        fun click() = onClick()
    }
}
