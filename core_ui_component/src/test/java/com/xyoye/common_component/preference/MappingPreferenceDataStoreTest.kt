package com.xyoye.common_component.preference

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MappingPreferenceDataStoreTest {
    @Test
    fun getReturnsMappedValue() {
        val store =
            MappingPreferenceDataStore(
                dataStoreName = "TestStore",
                booleanReaders = mapOf("bool_key" to { true }),
                stringReaders = mapOf("string_key" to { "value" }),
                intReaders = mapOf("int_key" to { 42 }),
            )

        assertTrue(store.getBoolean("bool_key", false))
        assertEquals("value", store.getString("string_key", "default"))
        assertEquals(42, store.getInt("int_key", -1))
    }

    @Test
    fun readerErrorsPropagateInsteadOfBecomingDefaults() {
        val failure = IllegalStateException("broken reader")
        val store =
            MappingPreferenceDataStore(
                dataStoreName = "TestStore",
                booleanReaders = mapOf("bool_key" to { throw failure }),
                stringReaders = mapOf("string_key" to { throw failure }),
                intReaders = mapOf("int_key" to { throw failure }),
            )

        assertSame(failure, assertThrows(IllegalStateException::class.java) { store.getBoolean("bool_key", false) })
        assertSame(failure, assertThrows(IllegalStateException::class.java) { store.getString("string_key", "default") })
        assertSame(failure, assertThrows(IllegalStateException::class.java) { store.getInt("int_key", -1) })
    }

    @Test
    fun unmappedReadersRetainDefaultValuesAndMappedNullRemainsNull() {
        val store = MappingPreferenceDataStore("TestStore", stringReaders = mapOf("nullable" to { null }))
        assertTrue(store.getBoolean("missing", true))
        assertEquals("default", store.getString("missing", "default"))
        assertEquals(42, store.getInt("missing", 42))
        assertEquals(null, store.getString("nullable", "default"))
    }

    @Test
    fun putCallsMappedWriters() {
        var booleanValue = false
        var stringValue: String? = null
        var intValue = 0

        val store =
            MappingPreferenceDataStore(
                dataStoreName = "TestStore",
                booleanWriters = mapOf("bool_key" to { value -> booleanValue = value }),
                stringWriters = mapOf("string_key" to { value -> stringValue = value }),
                intWriters = mapOf("int_key" to { value -> intValue = value }),
            )

        store.putBoolean("bool_key", true)
        store.putString("string_key", "updated")
        store.putInt("int_key", 7)

        assertTrue(booleanValue)
        assertEquals("updated", stringValue)
        assertEquals(7, intValue)
    }

    @Test
    fun missingWritersAreConfigurationErrors() {
        val store =
            MappingPreferenceDataStore(
                dataStoreName = "TestStore",
            )

        assertThrows(UnsupportedOperationException::class.java) { store.putBoolean("missing_bool", true) }
        assertThrows(UnsupportedOperationException::class.java) { store.putString("missing_string", "value") }
        assertThrows(UnsupportedOperationException::class.java) { store.putInt("missing_int", 1) }
    }

    @Test
    fun writerErrorsCannotReturnAsSuccessfulWrites() {
        val failure = IllegalStateException("broken writer")
        val store =
            MappingPreferenceDataStore(
                dataStoreName = "TestStore",
                booleanWriters = mapOf("bool_key" to { throw failure }),
                stringWriters = mapOf("string_key" to { throw failure }),
                intWriters = mapOf("int_key" to { throw failure })
            )
        assertSame(failure, assertThrows(IllegalStateException::class.java) { store.putBoolean("bool_key", true) })
        assertSame(failure, assertThrows(IllegalStateException::class.java) { store.putString("string_key", "value") })
        assertSame(failure, assertThrows(IllegalStateException::class.java) { store.putInt("int_key", 1) })
    }
}
