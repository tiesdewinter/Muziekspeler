package nl.muziekslot

import android.content.Context

object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("prefs", Context.MODE_PRIVATE)
    fun get(c: Context, key: String, def: Int) = p(c).getInt(key, def)
    fun put(c: Context, key: String, v: Int) = p(c).edit().putInt(key, v).apply()
    fun reset(c: Context) = p(c).edit().clear().apply()
}
