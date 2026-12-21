package com.zein.launcher.feature.unpack

import android.content.Context
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean

object ZeinAutoUnpack {
    private val started = AtomicBoolean(false)
    private val latch = CountDownLatch(1)

    @Volatile
    var isDone: Boolean = false
        private set

    fun ensureStarted(appContext: Context) {
        if (!started.compareAndSet(false, true)) return
        val ctx = appContext.applicationContext
        Thread {
            try {
                runCatching { UnpackSingleFilesTask(ctx).run() }
                Components.entries.forEach { comp ->
                    runCatching {
                        val task = UnpackComponentsTask(ctx, comp)
                        if (!task.isCheckFailed() && task.isNeedUnpack()) task.run()
                    }
                }
                Jre.entries.forEach { jre ->
                    runCatching {
                        val task = UnpackJreTask(ctx, jre)
                        if (!task.isCheckFailed() && task.isNeedUnpack()) task.run()
                    }
                }
            } finally {
                isDone = true
                latch.countDown()
            }
        }.start()
    }

    fun awaitReady() {
        if (!isDone) runCatching { latch.await() }
    }
}
