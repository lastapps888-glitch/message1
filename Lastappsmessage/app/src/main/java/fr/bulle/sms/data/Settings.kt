package fr.bulle.sms.data

import android.content.Context
import fr.bulle.sms.ui.AppStyle

object Settings {
    private fun prefs(c: Context) = c.getSharedPreferences("bulle", Context.MODE_PRIVATE)

    /** Envoyer aussi les réactions par SMS (sinon elles restent locales). */
    fun reactBySms(c: Context) = prefs(c).getBoolean("react_sms", true)
    fun setReactBySms(c: Context, v: Boolean) = prefs(c).edit().putBoolean("react_sms", v).apply()

    /** Style visuel (normal, One UI, Windows 7, iPhone). */
    fun style(c: Context) = AppStyle.from(prefs(c).getString("style", null))
    fun setStyle(c: Context, s: AppStyle) = prefs(c).edit().putString("style", s.id).apply()

    /** Faux tant que l'utilisateur n'a pas validé son choix à l'écran d'accueil. */
    fun styleChosen(c: Context) = prefs(c).getBoolean("style_done", false)
    fun setStyleChosen(c: Context) = prefs(c).edit().putBoolean("style_done", true).apply()
}
