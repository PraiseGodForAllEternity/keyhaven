// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.feel

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.core.content.edit
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs

/**
 * Key press sound packs, made for Keyhaven and bundled in the app (res/raw/kh_*), so they work offline.
 * Each pack has a sound for letters, space, delete and enter. "system" uses the phone's own click sounds.
 */
object SoundPacks {
    const val PREF = "keyhaven_sound_pack"
    const val SYSTEM = "system"

    /** [melodic] packs play letters at different notes of a pentatonic scale, so typing sounds like a tune */
    data class Pack(val id: String, val nameRes: Int, val key: Int, val space: Int, val delete: Int, val enter: Int,
                    val melodic: Boolean = false)

    val PACKS = listOf(
        Pack("mechanical", R.string.sound_mechanical, R.raw.kh_mech_key, R.raw.kh_mech_space, R.raw.kh_mech_del, R.raw.kh_mech_enter),
        Pack("typewriter", R.string.sound_typewriter, R.raw.kh_type_key, R.raw.kh_type_space, R.raw.kh_type_del, R.raw.kh_type_enter),
        Pack("soft", R.string.sound_soft, R.raw.kh_soft_key, R.raw.kh_soft_space, R.raw.kh_soft_del, R.raw.kh_soft_enter),
        Pack("bubble", R.string.sound_bubble, R.raw.kh_bub_key, R.raw.kh_bub_space, R.raw.kh_bub_del, R.raw.kh_bub_enter),
        Pack("retro", R.string.sound_retro, R.raw.kh_retro_key, R.raw.kh_retro_space, R.raw.kh_retro_del, R.raw.kh_retro_enter),
        Pack("thock", R.string.sound_thock, R.raw.kh_thock_key, R.raw.kh_thock_space, R.raw.kh_thock_del, R.raw.kh_thock_enter),
        Pack("clicky", R.string.sound_clicky, R.raw.kh_clicky_key, R.raw.kh_clicky_space, R.raw.kh_clicky_del, R.raw.kh_clicky_enter),
        Pack("wood", R.string.sound_wood, R.raw.kh_wood_key, R.raw.kh_wood_space, R.raw.kh_wood_del, R.raw.kh_wood_enter),
        Pack("crystal", R.string.sound_crystal, R.raw.kh_crystal_key, R.raw.kh_crystal_space, R.raw.kh_crystal_del, R.raw.kh_crystal_enter),
        Pack("drop", R.string.sound_drop, R.raw.kh_drop_key, R.raw.kh_drop_space, R.raw.kh_drop_del, R.raw.kh_drop_enter),
        Pack("piano", R.string.sound_piano, R.raw.kh_piano_key, R.raw.kh_piano_space, R.raw.kh_piano_del, R.raw.kh_piano_enter, melodic = true),
        Pack("marimba", R.string.sound_marimba, R.raw.kh_marimba_key, R.raw.kh_marimba_space, R.raw.kh_marimba_del, R.raw.kh_marimba_enter, melodic = true),
        Pack("kalimba", R.string.sound_kalimba, R.raw.kh_kalimba_key, R.raw.kh_kalimba_space, R.raw.kh_kalimba_del, R.raw.kh_kalimba_enter, melodic = true),
        Pack("scifi", R.string.sound_scifi, R.raw.kh_scifi_key, R.raw.kh_scifi_space, R.raw.kh_scifi_del, R.raw.kh_scifi_enter),
        Pack("popcorn", R.string.sound_popcorn, R.raw.kh_popcorn_key, R.raw.kh_popcorn_space, R.raw.kh_popcorn_del, R.raw.kh_popcorn_enter),
    )

    fun selected(prefs: SharedPreferences): String = prefs.getString(PREF, SYSTEM) ?: SYSTEM

    /** the pack in use: the edited theme's while trying it in the theme editor, else the chosen one */
    fun active(prefs: SharedPreferences): String =
        helium314.keyboard.keyhaven.themes.KeyhavenThemes.livePreview?.sound ?: selected(prefs)

    /** true while trying a theme that has its own sound, which plays even if key sounds are off */
    fun previewingSound() = helium314.keyboard.keyhaven.themes.KeyhavenThemes.livePreview?.sound.let { it != null && it != SYSTEM }

    /** Chooses a pack; any pack other than "system" also switches key press sound on. */
    fun select(context: Context, id: String) {
        context.prefs().edit {
            putString(PREF, id)
            if (id != SYSTEM) putBoolean(Settings.PREF_SOUND_ON, true)
        }
    }

    // sounds for the typeable theme preview in settings (separate from the keyboard's own)
    private var tapPool: SoundPool? = null
    private var tapPack: String? = null
    private var tapIds = IntArray(4)
    private var tapMelodic = false

    /** Plays one key sound of [packId] for [code], for typing on a theme preview. */
    @Synchronized
    fun tapPreview(context: Context, packId: String, code: Int) {
        if (code == 0) return
        if (packId == SYSTEM) {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager ?: return
            am.playSoundEffect(when (slot(code)) {
                1 -> android.media.AudioManager.FX_KEYPRESS_SPACEBAR
                2 -> android.media.AudioManager.FX_KEYPRESS_DELETE
                3 -> android.media.AudioManager.FX_KEYPRESS_RETURN
                else -> android.media.AudioManager.FX_KEYPRESS_STANDARD
            }, 0.7f)
            return
        }
        val pack = PACKS.firstOrNull { it.id == packId } ?: return
        if (tapPack != packId || tapPool == null) {
            tapPool?.release()
            val p = newPool(4)
            tapIds = intArrayOf(pack.key, pack.space, pack.delete, pack.enter).map { p.load(context, it, 1) }.toIntArray()
            tapPool = p
            tapPack = packId
            tapMelodic = pack.melodic
            // the first tap plays once its sound has loaded
            p.setOnLoadCompleteListener { pool, id, _ -> if (id == tapIds[slot(code)]) pool.play(id, 0.8f, 0.8f, 1, 0, rateFor(code, tapMelodic)) }
            return
        }
        tapPool?.play(tapIds[slot(code)], 0.8f, 0.8f, 1, 0, rateFor(code, tapMelodic))
    }

    private fun rateFor(code: Int, melodic: Boolean) =
        if (melodic && slot(code) == 0) PENTATONIC[((code % PENTATONIC.size) + PENTATONIC.size) % PENTATONIC.size] else 1f

    /** Key sounds on or off from the keyboard's own button; says which with a short message. */
    fun toggleSound(context: Context) {
        val prefs = context.prefs()
        val on = !prefs.getBoolean(Settings.PREF_SOUND_ON, helium314.keyboard.latin.settings.Defaults.PREF_SOUND_ON)
        prefs.edit { putBoolean(Settings.PREF_SOUND_ON, on) }
        val muted = if (on) mutedReason(context) else null
        android.widget.Toast.makeText(context, muted ?: if (on) R.string.sound_now_on else R.string.sound_now_off,
            android.widget.Toast.LENGTH_SHORT).show()
    }

    private var pool: SoundPool? = null
    private var melodic = false
    private val PENTATONIC = floatArrayOf(1f, 1.125f, 1.25f, 1.5f, 1.6667f, 2f, 0.75f, 0.8333f)
    private var loadedPack: String? = null
    /** sound ids in the pool: key, space, delete, enter */
    private var ids = IntArray(4)

    /** Prepares the selected pack (call when settings change). Returns false for the system sounds. */
    @Synchronized
    fun prepare(context: Context, packId: String): Boolean {
        if (packId == SYSTEM) { release(); return false }
        if (packId == loadedPack && pool != null) return true
        val pack = PACKS.firstOrNull { it.id == packId } ?: run { release(); return false }
        release()
        val p = newPool(6)
        ids = intArrayOf(pack.key, pack.space, pack.delete, pack.enter).map { p.load(context, it, 1) }.toIntArray()
        pool = p
        loadedPack = packId
        melodic = pack.melodic
        return true
    }

    /** key sounds play like the system's own key clicks: on the system volume, and not when the phone is on vibrate or silent */
    private fun newPool(streams: Int) = SoundPool.Builder()
        .setMaxStreams(streams)
        .setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build())
        .build()

    /** Why key sounds can't be heard right now (a string resource), or null if they can. */
    fun mutedReason(context: Context): Int? {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager ?: return null
        return when {
            am.ringerMode != android.media.AudioManager.RINGER_MODE_NORMAL -> R.string.sound_muted_ringer
            am.getStreamVolume(android.media.AudioManager.STREAM_SYSTEM) == 0 -> R.string.sound_muted_volume
            else -> null
        }
    }

    @Synchronized
    fun release() {
        pool?.release()
        pool = null
        loadedPack = null
    }

    /** Plays the pack's sound for [code]; [volume] 0..1. Returns false if no pack is loaded. */
    fun play(code: Int, volume: Float): Boolean {
        val p = pool ?: return false
        val id = ids[slot(code)]
        if (id == 0) return false
        // melodic packs: each letter gets its own note (pentatonic, so any mix sounds pleasant)
        val rate = if (melodic && slot(code) == 0) PENTATONIC[((code % PENTATONIC.size) + PENTATONIC.size) % PENTATONIC.size] else 1f
        p.play(id, volume, volume, 1, 0, rate)
        return true
    }

    /** 0 key, 1 space, 2 delete, 3 enter */
    fun slot(code: Int) = when (code) {
        Constants.CODE_SPACE -> 1
        KeyCode.DELETE -> 2
        Constants.CODE_ENTER -> 3
        else -> 0
    }

    /** Plays a short sample of a pack once, for choosing it in settings. */
    fun preview(context: Context, packId: String) {
        val pack = PACKS.firstOrNull { it.id == packId } ?: return
        // same sound channel as typing, so the sample is exactly as loud as the keys will be
        val p = newPool(4)
        val samples = listOf(pack.key, pack.key, pack.space, pack.enter)
        var loaded = 0
        val loadedIds = samples.map { p.load(context, it, 1) }
        p.setOnLoadCompleteListener { pool, _, _ ->
            if (++loaded < samples.size) return@setOnLoadCompleteListener
            // type a little rhythm: key, key, space, enter
            val handler = android.os.Handler(android.os.Looper.getMainLooper())
            loadedIds.forEachIndexed { i, id -> handler.postDelayed({ pool.play(id, 0.8f, 0.8f, 1, 0, 1f) }, i * 160L) }
            handler.postDelayed({ pool.release() }, samples.size * 160L + 1200L)
        }
    }
}
