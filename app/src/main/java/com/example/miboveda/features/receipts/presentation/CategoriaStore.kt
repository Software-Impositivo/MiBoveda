package com.example.miboveda.features.receipts.presentation

import android.content.Context
import com.example.miboveda.features.receipts.domain.model.Categoria
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf

/**
 * Contenedor de estado de las categorías (por eso vive en presentation y no en domain:
 * usa estado de Compose y SharedPreferences).
 *
 * Categorías de gasto: las 8 base (enum [Categoria], renombrables) más las que el
 * usuario agrega. Los nombres personalizados y las categorías extra se guardan en
 * SharedPreferences. `mutableStateMapOf` / `mutableStateListOf` son snapshots de
 * Compose, así que leer `labelFor(...)` o `todas()` desde un composable lo hace
 * recomponer automáticamente al cambiar.
 */
object CategoriaStore {

    /** Una categoría visible: [id] estable (nombre de enum o nombre custom) + [label]. */
    data class CategoriaItem(val id: String, val label: String)

    private const val PREFS_NAME = "categoria_store"
    private const val KEY_OVERRIDE_PREFIX = "override_"
    private const val KEY_CUSTOM_IDS = "custom_ids"

    // Renombres de categorías base: enumName -> label personalizado.
    private val overrides = mutableStateMapOf<String, String>()
    // Nombres (ids) de categorías agregadas por el usuario.
    private val customIds = mutableStateListOf<String>()

    @Volatile
    private var initialized = false

    /**
     * Carga los nombres guardados. Solo la primera vez: después el estado en memoria ya está al
     * día (rename/add/remove actualizan memoria y disco), y la sincronización en segundo plano
     * también lo llama sin pisar lo que muestra la pantalla.
     */
    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        Categoria.entries.forEach { c ->
            prefs.getString(KEY_OVERRIDE_PREFIX + c.name, null)?.let { overrides[c.name] = it }
        }
        prefs.getStringSet(KEY_CUSTOM_IDS, emptySet())?.let { set ->
            customIds.clear()
            customIds.addAll(set.sorted())
        }
    }

    /** Todas las categorías (base + custom), en orden. */
    fun todas(): List<CategoriaItem> {
        val base = Categoria.entries.map { CategoriaItem(it.name, labelFor(it.name)) }
        val extra = customIds.map { CategoriaItem(it, it) }
        return base + extra
    }

    /** Etiqueta efectiva para un id de categoría (enum o custom). */
    fun labelFor(id: String): String {
        val base = Categoria.entries.firstOrNull { it.name == id }
        return overrides[id] ?: base?.label ?: id
    }

    /** Renombra una categoría base. Si el nombre queda vacío, se restaura el default. */
    fun rename(context: Context, id: String, label: String) {
        val trimmed = label.trim()
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        if (trimmed.isBlank()) {
            overrides.remove(id)
            editor.remove(KEY_OVERRIDE_PREFIX + id)
        } else {
            overrides[id] = trimmed
            editor.putString(KEY_OVERRIDE_PREFIX + id, trimmed)
        }
        editor.apply()
    }

    /** Agrega una categoría nueva. Devuelve false si el nombre está vacío o ya existe. */
    fun add(context: Context, name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return false
        if (Categoria.entries.any { it.name.equals(trimmed, ignoreCase = true) }) return false
        if (customIds.any { it.equals(trimmed, ignoreCase = true) }) return false
        customIds.add(trimmed)
        persistCustom(context)
        return true
    }

    /** Elimina una categoría agregada por el usuario. */
    fun removeCustom(context: Context, id: String) {
        if (customIds.remove(id)) persistCustom(context)
    }

    private fun persistCustom(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_CUSTOM_IDS, customIds.toSet())
            .apply()
    }
}
