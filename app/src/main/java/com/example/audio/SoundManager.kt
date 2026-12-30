package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import com.example.R

class SoundManager private constructor(private val context: Context) {
    private var soundPool: SoundPool? = null
    private val soundMap = HashMap<String, Int>()

    init {
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            
            soundPool = SoundPool.Builder()
                .setMaxStreams(5)
                .setAudioAttributes(attrs)
                .build()
                
            preloadSounds()
        } catch (e: Exception) {
            Log.e("SoundManager", "Error initializing SoundPool: ${e.message}")
        }
    }

    private fun preloadSounds() {
        try {
            val sp = soundPool ?: return
            
            // Map raw audio resources to keys
            soundMap["correct"] = sp.load(context, R.raw.correct, 1)
            soundMap["success"] = sp.load(context, R.raw.success, 1)
            soundMap["completed"] = sp.load(context, R.raw.success, 1)
            soundMap["levelup"] = sp.load(context, R.raw.success, 1)
            soundMap["achievement"] = sp.load(context, R.raw.achievement, 1)
        } catch (e: Exception) {
            Log.e("SoundManager", "Error preloading raw sounds: ${e.message}")
        }
    }

    fun playSound(name: String) {
        val id = soundMap[name] ?: return
        try {
            soundPool?.play(id, 1.0f, 1.0f, 1, 0, 1.0f)
        } catch (e: Exception) {
            Log.e("SoundManager", "Error playing sound $name: ${e.message}")
        }
    }

    fun release() {
        try {
            soundPool?.release()
            soundPool = null
            soundMap.clear()
        } catch (e: Exception) {
            Log.e("SoundManager", "Error releasing SoundPool: ${e.message}")
        }
    }

    companion object {
        @Volatile
        private var instance: SoundManager? = null

        fun getInstance(context: Context): SoundManager {
            return instance ?: synchronized(this) {
                instance ?: SoundManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
