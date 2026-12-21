package com.prismtechbd.leveluptodo.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.prismtechbd.leveluptodo.R

/** Three short sounds: a tick for a task, a chime for the daily goal, a fanfare for level-ups and achievements. */
object Sounds {
    private var pool: SoundPool? = null
    private var tick = 0
    private var chime = 0
    private var fanfare = 0

    fun init(context: Context) {
        if (pool != null) return
        val p = SoundPool.Builder()
            .setMaxStreams(3)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .build()
        tick = p.load(context, R.raw.tick, 1)
        chime = p.load(context, R.raw.chime, 1)
        fanfare = p.load(context, R.raw.fanfare, 1)
        pool = p
    }

    private fun play(id: Int) { pool?.play(id, 0.8f, 0.8f, 1, 0, 1f) }
    fun tick() = play(tick)
    fun chime() = play(chime)
    fun fanfare() = play(fanfare)
}
