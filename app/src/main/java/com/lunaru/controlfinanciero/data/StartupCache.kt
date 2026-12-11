package com.lunaru.controlfinanciero.data

import android.content.Context
import androidx.core.content.edit
import java.util.Date

/**
 * Caché local de arranque. Guarda el rol de la cuenta, el último estado de
 * licencia y el acento del negocio para que la app pueda abrir sin esperar dos
 * viajes a Firestore. Todo se revalida en segundo plano.
 *
 * También guarda el último negocio abierto para que el widget de escritorio
 * sepa qué agenda mostrar (los administradores no tienen uid de negocio).
 */
class StartupCache(context: Context) {

    private val prefs = context.getSharedPreferences("lunaru_startup_cache", Context.MODE_PRIVATE)

    // --- Rol de la cuenta ---
    fun role(uid: String): String? = prefs.getString("role_$uid", null)

    fun saveRole(uid: String, isAdmin: Boolean) {
        prefs.edit { putString("role_$uid", if (isAdmin) "admin" else "owner") }
    }

    // --- Licencia por negocio ---
    fun license(negocioId: String): Negocio? {
        val name = prefs.getString("license_${negocioId}_nombre", null) ?: return null
        val state = prefs.getString("license_${negocioId}_estado", "ACTIVO") ?: "ACTIVO"
        val expires = prefs.getLong("license_${negocioId}_vence", 0L)
        val owner = prefs.getString("license_${negocioId}_dueno", "") ?: ""
        return Negocio(
            nombreLocal = name,
            dueno = owner,
            estadoLicencia = state,
            fechaVencimiento = Date(expires),
        )
    }

    fun licenseCachedAt(negocioId: String): Long =
        prefs.getLong("license_${negocioId}_cached_at", 0L)

    fun saveLicense(negocioId: String, negocio: Negocio) {
        prefs.edit {
            putString("license_${negocioId}_nombre", negocio.nombreLocal)
            putString("license_${negocioId}_dueno", negocio.dueno)
            putString("license_${negocioId}_estado", negocio.estadoLicencia)
            putLong("license_${negocioId}_vence", negocio.fechaVencimiento.time)
            putLong("license_${negocioId}_cached_at", System.currentTimeMillis())
        }
    }

    // --- Acento visual por negocio ---
    fun accent(negocioId: String): String? = prefs.getString("accent_$negocioId", null)

    fun lastAccent(): String = prefs.getString("last_accent", DEFAULT_ACCENT) ?: DEFAULT_ACCENT

    fun saveAccent(negocioId: String, accentKey: String) {
        prefs.edit {
            putString("accent_$negocioId", accentKey)
            putString("last_accent", accentKey)
        }
    }

    fun saveLastAccent(accentKey: String) {
        prefs.edit { putString("last_accent", accentKey) }
    }

    // --- Último negocio abierto (para el widget de escritorio) ---
    fun lastNegocioId(): String? = prefs.getString("last_negocio_id", null)

    fun saveLastNegocioId(negocioId: String?) {
        prefs.edit {
            if (negocioId.isNullOrBlank()) remove("last_negocio_id") else putString("last_negocio_id", negocioId)
        }
    }

    private companion object {
        const val DEFAULT_ACCENT = "EMERALD"

        /** Ventana de gracia sin conexión para confiar en la licencia cacheada. */
        const val LICENSE_CACHE_GRACE_MS = 72L * 60L * 60L * 1000L
    }

    fun isLicenseCacheFresh(negocioId: String): Boolean {
        val cachedAt = licenseCachedAt(negocioId)
        return cachedAt > 0L && (System.currentTimeMillis() - cachedAt) <= LICENSE_CACHE_GRACE_MS
    }
}
