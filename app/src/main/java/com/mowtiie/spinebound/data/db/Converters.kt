package com.mowtiie.spinebound.data.db

import androidx.room.TypeConverter
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator

class Converters {
    @TypeConverter
    fun locatorToJson(locator: Locator?): String? = locator?.toJSON()?.toString()

    @TypeConverter
    fun stringsToJson(strings: List<String>?): String? = strings?.let { JSONArray(it).toString() }

    // A damaged list is no list, which is better than crashing the library.
    @TypeConverter
    fun jsonToStrings(json: String?): List<String>? = json?.let {
        try {
            val array = JSONArray(it)
            List(array.length()) { index -> array.getString(index) }
        } catch (_: JSONException) {
            null
        }
    }

    // An unreadable position loses the reader's place, which is better than crashing the library.
    @TypeConverter
    fun jsonToLocator(json: String?): Locator? = json?.let {
        try {
            Locator.fromJSON(JSONObject(it))
        } catch (_: JSONException) {
            null
        }
    }
}
