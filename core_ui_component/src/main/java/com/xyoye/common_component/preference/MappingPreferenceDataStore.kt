package com.xyoye.common_component.preference

import androidx.preference.PreferenceDataStore

open class MappingPreferenceDataStore(
    private val dataStoreName: String,
    private val booleanReaders: Map<String, () -> Boolean> = emptyMap(),
    private val booleanWriters: Map<String, (Boolean) -> Unit> = emptyMap(),
    private val stringReaders: Map<String, () -> String?> = emptyMap(),
    private val stringWriters: Map<String, (String?) -> Unit> = emptyMap(),
    private val intReaders: Map<String, () -> Int> = emptyMap(),
    private val intWriters: Map<String, (Int) -> Unit> = emptyMap(),
) : PreferenceDataStore() {
    override fun getBoolean(
        key: String?,
        defValue: Boolean
    ): Boolean {
        val resolvedKey = key ?: return super.getBoolean(key, defValue)
        val reader = booleanReaders[resolvedKey] ?: return super.getBoolean(key, defValue)
        return reader()
    }

    override fun putBoolean(
        key: String?,
        value: Boolean
    ) {
        val resolvedKey = key ?: return super.putBoolean(key, value)
        val writer =
            booleanWriters[resolvedKey]
                ?: throw UnsupportedOperationException("$dataStoreName: no Boolean writer for key $resolvedKey")
        writer(value)
    }

    override fun getString(
        key: String?,
        defValue: String?
    ): String? {
        val resolvedKey = key ?: return super.getString(key, defValue)
        val reader = stringReaders[resolvedKey] ?: return super.getString(key, defValue)
        return reader()
    }

    override fun putString(
        key: String?,
        value: String?
    ) {
        val resolvedKey = key ?: return super.putString(key, value)
        val writer =
            stringWriters[resolvedKey]
                ?: throw UnsupportedOperationException("$dataStoreName: no String writer for key $resolvedKey")
        writer(value)
    }

    override fun getInt(
        key: String?,
        defValue: Int
    ): Int {
        val resolvedKey = key ?: return super.getInt(key, defValue)
        val reader = intReaders[resolvedKey] ?: return super.getInt(key, defValue)
        return reader()
    }

    override fun putInt(
        key: String?,
        value: Int
    ) {
        val resolvedKey = key ?: return super.putInt(key, value)
        val writer =
            intWriters[resolvedKey]
                ?: throw UnsupportedOperationException("$dataStoreName: no Int writer for key $resolvedKey")
        writer(value)
    }
}
