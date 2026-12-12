package com.camrar

import java.util.concurrent.Executor
import java.util.concurrent.Executors

/** Executor IO tunggal yang dipakai untuk penulisan file capture. */
object IoExecutor {
    private val executor: Executor by lazy {
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "camrar-image-io")
        }
    }

    fun get(): Executor = executor
}
