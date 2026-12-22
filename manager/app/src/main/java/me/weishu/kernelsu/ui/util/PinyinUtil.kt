package me.weishu.kernelsu.ui.util

import android.icu.text.Transliterator
import android.util.LruCache

object PinyinUtil {

    private val cache = LruCache<String, String>(1024)

    private val transliterator: Transliterator by lazy {
        Transliterator.getInstance("Han-Latin; Latin-ASCII; Lower")
    }

    @Synchronized
    fun toPinyin(input: String): String = cache.get(input)
        ?: transliterator.transliterate(input).replace(" ", "").also { cache.put(input, it) }
}
