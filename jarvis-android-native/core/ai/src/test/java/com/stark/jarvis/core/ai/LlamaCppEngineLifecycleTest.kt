package com.stark.jarvis.core.ai

import android.content.Context
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
class LlamaCppEngineLifecycleTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private fun fixtureDir(name: String) = File(context.cacheDir, "llama-tests/$name-${System.nanoTime()}").apply { mkdirs() }
    private fun writeTinyGguf(dir: File) = File(dir, LlamaCppAIEngine.RECOMMENDED_MODEL_FILE).apply { writeBytes(byteArrayOf(0x47, 0x47, 0x55, 0x46)) }

    private class FakeRuntime(private val load: () -> Long = { 42L }, private val infer: () -> String = { "resposta simulada" }) : LlamaCppRuntime {
        val loadCalls = AtomicInteger()
        val generateCalls = AtomicInteger()
        val freeCalls = AtomicInteger()
        override fun loadModel(modelPath: String, contextSize: Int, threads: Int): Long { loadCalls.incrementAndGet(); return load() }
        override fun generate(handle: Long, prompt: String, maxTokens: Int, temperature: Float): String { generateCalls.incrementAndGet(); return infer() }
        override fun free(handle: Long) { freeCalls.incrementAndGet() }
    }

    @Test fun loadIntoRam_createsNativeHandleAndReusesIt(): Unit {
        val dir = fixtureDir("load"); writeTinyGguf(dir)
        val runtime = FakeRuntime()
        val engine = LlamaCppAIEngine(context, runtime, dir, minModelBytes = 4)
        assertTrue(engine.loadIntoRam())
        assertEquals(ModelStatus.Loaded, engine.currentStatus)
        assertTrue(engine.isQuantizedModelLoaded)
        assertTrue(engine.loadIntoRam())
        assertEquals(1, runtime.loadCalls.get())
        engine.unloadFromRam()
        assertEquals(1, runtime.freeCalls.get())
        dir.deleteRecursively()
    }

    @Test fun loadIntoRam_rejectsInvalidGgufHeader(): Unit {
        val dir = fixtureDir("invalid-header")
        File(dir, LlamaCppAIEngine.RECOMMENDED_MODEL_FILE).writeBytes(byteArrayOf(0x00, 0x00, 0x00, 0x00))
        val runtime = FakeRuntime()
        val engine = LlamaCppAIEngine(context, runtime, dir, minModelBytes = 4)
        assertFalse(engine.loadIntoRam())
        assertTrue(engine.currentStatus is ModelStatus.Error)
        assertEquals(0, runtime.loadCalls.get())
        dir.deleteRecursively()
    }

    @Test fun loadIntoRam_reportsNativeInitializationFailure(): Unit {
        val dir = fixtureDir("load-failure"); writeTinyGguf(dir)
        val runtime = FakeRuntime(load = { throw IllegalStateException("native init failed") })
        val engine = LlamaCppAIEngine(context, runtime, dir, minModelBytes = 4)
        assertFalse(engine.loadIntoRam())
        assertTrue(engine.currentStatus is ModelStatus.Error)
        assertFalse(engine.isQuantizedModelLoaded)
        dir.deleteRecursively()
    }

    @Test fun processIntent_returnsExplicitFailureWhenNativeInferenceFails(): Unit = runBlocking {
        val dir = fixtureDir("infer-failure"); writeTinyGguf(dir)
        val runtime = FakeRuntime(infer = { throw IllegalStateException("decode failed") })
        val engine = LlamaCppAIEngine(context, runtime, dir, minModelBytes = 4)
        val result = engine.processIntent("teste")
        assertTrue(result.replyText.contains("Falha durante a inferência local"))
        assertEquals(0f, result.confidence, 0f)
        assertEquals(1, runtime.generateCalls.get())
        dir.deleteRecursively()
    }

    @Test fun cancellationDuringNativeInference_discardsResultAfterNativeCallReturns(): Unit = runBlocking {
        val dir = fixtureDir("cancel"); writeTinyGguf(dir)
        val entered = CountDownLatch(1); val release = CountDownLatch(1)
        val runtime = FakeRuntime(infer = { entered.countDown(); check(release.await(15, TimeUnit.SECONDS)); "resposta que deve ser descartada" })
        val engine = LlamaCppAIEngine(context, runtime, dir, minModelBytes = 4)
        val task = async(Dispatchers.Default) { engine.processIntent("cancele") }
        assertTrue("inferência não iniciou", entered.await(15, TimeUnit.SECONDS))
        task.cancel(); release.countDown(); task.cancelAndJoin()
        assertTrue(task.isCancelled)
        assertEquals(1, runtime.generateCalls.get())
        // JNI síncrono não é interrompido com segurança: o resultado é descartado após o retorno nativo.
        dir.deleteRecursively()
    }
}