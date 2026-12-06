package com.x1colegal.browserengine

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.util.Xml
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.Charset
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.Executors

internal class AppPrefs private constructor(
    private val file: File,
    legacyFile: File?
) : SharedPreferences {
    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArraySet<SharedPreferences.OnSharedPreferenceChangeListener>()
    private val data = LinkedHashMap<String, Any?>()

    init {
        file.parentFile?.mkdirs()
        if (file.exists()) {
            val migrated = loadFromFile(file, CP1252)
            if (migrated) persistLocked()
        } else if (legacyFile != null && legacyFile.exists()) {
            loadFromFile(legacyFile, Charsets.UTF_8)
            persistLocked()
            runCatching { legacyFile.delete() }
        }
    }

    private fun loadFromFile(source: File, charset: Charset): Boolean {
        var migrated = false
        runCatching {
            FileInputStream(source).use { input ->
                val parser = Xml.newPullParser()
                parser.setInput(input, charset.name())
                var event = parser.eventType
                var inMap = false
                var currentSetKey: String? = null
                var currentSet: MutableSet<String>? = null
                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_TAG -> {
                            when (parser.name) {
                                "map" -> inMap = true
                                "set" -> if (inMap) {
                                    currentSetKey = parser.getAttributeValue(null, "name")
                                    currentSet = LinkedHashSet()
                                }
                                "string" -> {
                                    val name = parser.getAttributeValue(null, "name")
                                    val text = parser.nextText()
                                    if (currentSet != null) {
                                        currentSet.add(text)
                                    } else if (inMap && name != null) {
                                        val parsed = tryParseJsonContainer(text)
                                        if (parsed != null) {
                                            data[name] = formatJsonContainer(parsed)
                                            migrated = true
                                        } else {
                                            data[name] = text
                                        }
                                    }
                                }
                                "array" -> if (inMap) {
                                    val name = parser.getAttributeValue(null, "name")
                                    val arr = readStructuredElement(parser, isObject = false) as JSONArray
                                    if (name != null) data[name] = arr.toString(2)
                                }
                                "object" -> if (inMap) {
                                    val name = parser.getAttributeValue(null, "name")
                                    val obj = readStructuredElement(parser, isObject = true) as JSONObject
                                    if (name != null) data[name] = obj.toString(2)
                                }
                                "boolean" -> if (inMap) {
                                    val name = parser.getAttributeValue(null, "name")
                                    val value = parser.getAttributeValue(null, "value")
                                    if (name != null && value != null) data[name] = value.toBoolean()
                                }
                                "int" -> if (inMap) {
                                    val name = parser.getAttributeValue(null, "name")
                                    val value = parser.getAttributeValue(null, "value")?.toIntOrNull()
                                    if (name != null && value != null) data[name] = value
                                }
                                "long" -> if (inMap) {
                                    val name = parser.getAttributeValue(null, "name")
                                    val value = parser.getAttributeValue(null, "value")?.toLongOrNull()
                                    if (name != null && value != null) data[name] = value
                                }
                                "float" -> if (inMap) {
                                    val name = parser.getAttributeValue(null, "name")
                                    val value = parser.getAttributeValue(null, "value")?.toFloatOrNull()
                                    if (name != null && value != null) data[name] = value
                                }
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            if (parser.name == "set" && currentSetKey != null && currentSet != null) {
                                data[currentSetKey] = currentSet
                                currentSetKey = null
                                currentSet = null
                            } else if (parser.name == "map") {
                                inMap = false
                            }
                        }
                    }
                    event = parser.next()
                }
            }
        }
        return migrated
    }

    private val persistLock = Any()

    private fun persistLocked(): Boolean = synchronized(persistLock) {
        persistSnapshotLocked(LinkedHashMap(data))
    }

    private fun persistSnapshotLocked(snapshot: Map<String, Any?>): Boolean {
        val dir = file.parentFile ?: return false
        if (!dir.exists() && !dir.mkdirs()) return false
        val temp = File(dir, "${file.name}.tmp")
        return runCatching {
            FileOutputStream(temp).use { out ->
                val serializer = Xml.newSerializer()
                serializer.setOutput(out, CP1252.name())
                serializer.startDocument(CP1252.name(), true)
                serializer.text("\n")
                serializer.startTag(null, "map")
                serializer.text("\n")
                for ((key, value) in snapshot) {
                    when (value) {
                        is String -> {
                            val parsed = tryParseJsonContainer(value)
                            if (parsed != null) {
                                writeStructuredElement(serializer, key, parsed, indentLevel = 1)
                            } else {
                                serializer.text("    ")
                                serializer.startTag(null, "string")
                                serializer.attribute(null, "name", key)
                                serializer.text(value)
                                serializer.endTag(null, "string")
                                serializer.text("\n")
                            }
                        }
                        is Boolean -> {
                            serializer.text("    ")
                            serializer.startTag(null, "boolean")
                            serializer.attribute(null, "name", key)
                            serializer.attribute(null, "value", value.toString())
                            serializer.endTag(null, "boolean")
                            serializer.text("\n")
                        }
                        is Int -> {
                            serializer.text("    ")
                            serializer.startTag(null, "int")
                            serializer.attribute(null, "name", key)
                            serializer.attribute(null, "value", value.toString())
                            serializer.endTag(null, "int")
                            serializer.text("\n")
                        }
                        is Long -> {
                            serializer.text("    ")
                            serializer.startTag(null, "long")
                            serializer.attribute(null, "name", key)
                            serializer.attribute(null, "value", value.toString())
                            serializer.endTag(null, "long")
                            serializer.text("\n")
                        }
                        is Float -> {
                            serializer.text("    ")
                            serializer.startTag(null, "float")
                            serializer.attribute(null, "name", key)
                            serializer.attribute(null, "value", value.toString())
                            serializer.endTag(null, "float")
                            serializer.text("\n")
                        }
                        is Set<*> -> {
                            serializer.text("    ")
                            serializer.startTag(null, "set")
                            serializer.attribute(null, "name", key)
                            serializer.text("\n")
                            for (item in value) {
                                if (item is String) {
                                    serializer.text("        ")
                                    serializer.startTag(null, "string")
                                    serializer.text(item)
                                    serializer.endTag(null, "string")
                                    serializer.text("\n")
                                }
                            }
                            serializer.text("    ")
                            serializer.endTag(null, "set")
                            serializer.text("\n")
                        }
                    }
                }
                serializer.endTag(null, "map")
                serializer.text("\n")
                serializer.endDocument()
            }
            if (file.exists()) file.delete()
            temp.renameTo(file)
        }.getOrElse {
            runCatching { temp.delete() }
            false
        }
    }

    override fun getAll(): MutableMap<String, *> = synchronized(lock) { LinkedHashMap(data) }

    override fun getString(key: String?, defValue: String?): String? = synchronized(lock) {
        (data[key] as? String) ?: defValue
    }

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        synchronized(lock) {
            val value = data[key] as? Set<String> ?: return@synchronized defValues
            LinkedHashSet(value)
        }

    override fun getInt(key: String?, defValue: Int): Int = synchronized(lock) {
        (data[key] as? Int) ?: defValue
    }

    override fun getLong(key: String?, defValue: Long): Long = synchronized(lock) {
        (data[key] as? Long) ?: defValue
    }

    override fun getFloat(key: String?, defValue: Float): Float = synchronized(lock) {
        (data[key] as? Float) ?: defValue
    }

    override fun getBoolean(key: String?, defValue: Boolean): Boolean = synchronized(lock) {
        (data[key] as? Boolean) ?: defValue
    }

    override fun contains(key: String?): Boolean = synchronized(lock) { data.containsKey(key) }

    override fun edit(): SharedPreferences.Editor = EditorImpl()

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) {
        if (listener != null) listeners.add(listener)
    }

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) {
        if (listener != null) listeners.remove(listener)
    }

    private inner class EditorImpl : SharedPreferences.Editor {
        private val pending = LinkedHashMap<String, Any?>()
        private var clearRequested = false

        override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value?.let { v ->
                tryParseJsonContainer(v)?.let(::formatJsonContainer) ?: v
            }
        }

        override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = values?.let { LinkedHashSet(it) }
        }

        override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }

        override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }

        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }

        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }

        override fun remove(key: String?): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = REMOVED
        }

        override fun clear(): SharedPreferences.Editor = apply {
            clearRequested = true
        }

        override fun commit(): Boolean {
            val changed = applyInMemoryLocked()
            val ok = synchronized(persistLock) {
                val snapshot = synchronized(lock) { LinkedHashMap(data) }
                persistSnapshotLocked(snapshot)
            }
            notifyListeners(changed)
            return ok
        }

        override fun apply() {
            val changed = applyInMemoryLocked()
            val snapshot = synchronized(lock) { LinkedHashMap(data) }
            ioExecutor.execute {
                synchronized(persistLock) {
                    persistSnapshotLocked(snapshot)
                }
            }
            notifyListeners(changed)
        }

        private fun applyInMemoryLocked(): List<String> {
            val changed = ArrayList<String>()
            synchronized(lock) {
                if (clearRequested) {
                    if (data.isNotEmpty()) {
                        changed.addAll(data.keys)
                        data.clear()
                    }
                    clearRequested = false
                }
                for ((key, value) in pending) {
                    if (value === REMOVED || value == null) {
                        if (data.containsKey(key)) {
                            data.remove(key)
                            if (key !in changed) changed.add(key)
                        }
                    } else if (data[key] != value) {
                        data[key] = value
                        if (key !in changed) changed.add(key)
                    }
                }
                pending.clear()
            }
            return changed
        }
    }

    private fun notifyListeners(changed: List<String>) {
        if (changed.isEmpty() || listeners.isEmpty()) return
        val dispatch = Runnable {
            for (key in changed) {
                for (listener in listeners) {
                    listener.onSharedPreferenceChanged(this, key)
                }
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) dispatch.run()
        else mainHandler.post(dispatch)
    }

    companion object {
        private val CP1252: Charset = Charset.forName("windows-1252")
        private val REMOVED = Any()
        private val instances = ConcurrentHashMap<String, AppPrefs>()
        private val ioExecutor = Executors.newSingleThreadExecutor()

        private fun tryParseJsonContainer(value: String): Any? {
            val trimmed = value.trim()
            return when {
                trimmed.startsWith("{") && trimmed.endsWith("}") ->
                    runCatching { JSONObject(trimmed) }.getOrNull()
                trimmed.startsWith("[") && trimmed.endsWith("]") ->
                    runCatching { JSONArray(trimmed) }.getOrNull()
                else -> null
            }
        }

        private fun formatJsonContainer(parsed: Any): String = when (parsed) {
            is JSONObject -> parsed.toString(2)
            is JSONArray -> parsed.toString(2)
            else -> parsed.toString()
        }

        private fun readStructuredElement(parser: XmlPullParser, isObject: Boolean): Any {
            val targetObj = if (isObject) JSONObject() else null
            val targetArr = if (isObject) null else JSONArray()
            fun putValue(name: String?, value: Any?) {
                if (isObject) {
                    if (name != null) targetObj!!.put(name, value ?: JSONObject.NULL)
                } else {
                    targetArr!!.put(value ?: JSONObject.NULL)
                }
            }
            var event = parser.next()
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.getAttributeValue(null, "name")
                        when (parser.name) {
                            "object" -> putValue(name, readStructuredElement(parser, isObject = true))
                            "array" -> putValue(name, readStructuredElement(parser, isObject = false))
                            "string" -> putValue(name, parser.nextText())
                            "boolean" -> putValue(name, parser.getAttributeValue(null, "value")?.toBoolean() ?: false)
                            "int" -> putValue(name, parser.getAttributeValue(null, "value")?.toIntOrNull() ?: 0)
                            "long" -> putValue(name, parser.getAttributeValue(null, "value")?.toLongOrNull() ?: 0L)
                            "double" -> putValue(name, parser.getAttributeValue(null, "value")?.toDoubleOrNull() ?: 0.0)
                            "null" -> putValue(name, JSONObject.NULL)
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if ((isObject && parser.name == "object") || (!isObject && parser.name == "array")) {
                            return targetObj ?: targetArr!!
                        }
                    }
                }
                event = parser.next()
            }
            return targetObj ?: targetArr!!
        }

        private fun writeStructuredElement(
            serializer: org.xmlpull.v1.XmlSerializer,
            name: String?,
            value: Any?,
            indentLevel: Int
        ) {
            val indent = "    ".repeat(indentLevel)
            fun openTag(tag: String) {
                serializer.text(indent)
                serializer.startTag(null, tag)
                if (name != null) serializer.attribute(null, "name", name)
            }
            fun closeScalar(tag: String, attrValue: String) {
                openTag(tag)
                serializer.attribute(null, "value", attrValue)
                serializer.endTag(null, tag)
                serializer.text("\n")
            }
            when (value) {
                null, JSONObject.NULL -> {
                    openTag("null")
                    serializer.endTag(null, "null")
                    serializer.text("\n")
                }
                is Boolean -> closeScalar("boolean", value.toString())
                is Int -> closeScalar("int", value.toString())
                is Long -> closeScalar("long", value.toString())
                is Double, is Float -> closeScalar("double", value.toString())
                is JSONObject -> {
                    openTag("object")
                    serializer.text("\n")
                    val keys = value.keys()
                    while (keys.hasNext()) {
                        val childKey = keys.next()
                        writeStructuredElement(serializer, childKey, value.opt(childKey), indentLevel + 1)
                    }
                    serializer.text(indent)
                    serializer.endTag(null, "object")
                    serializer.text("\n")
                }
                is JSONArray -> {
                    openTag("array")
                    serializer.text("\n")
                    for (i in 0 until value.length()) {
                        writeStructuredElement(serializer, null, value.opt(i), indentLevel + 1)
                    }
                    serializer.text(indent)
                    serializer.endTag(null, "array")
                    serializer.text("\n")
                }
                else -> {
                    openTag("string")
                    serializer.text(value.toString())
                    serializer.endTag(null, "string")
                    serializer.text("\n")
                }
            }
        }

        fun get(context: Context, name: String): SharedPreferences {
            val app = context.applicationContext
            return instances.getOrPut(name) {
                val prefsDir = File(app.filesDir, "prefs")
                val target = File(prefsDir, "$name.xml")
                val legacy = app.filesDir.parentFile?.let { File(File(it, "shared_prefs"), "$name.xml") }
                AppPrefs(target, legacy)
            }
        }
    }
}

