package com.example

import com.example.utils.CryptoConfig
import com.example.utils.CryptoException
import com.example.utils.CryptoManager
import com.example.utils.NoteSessionClosedException
import com.example.utils.NoteSessionVault
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

class NoteSessionVaultTest {

    private fun sampleDek(seed: Int = 1): ByteArray =
        ByteArray(CryptoConfig.AES_KEY_SIZE_BYTES) { idx -> ((seed * 31 + idx) and 0xFF).toByte() }

    private fun ByteArray.isAllZero(): Boolean = all { it == 0.toByte() }

    @Test
    fun `valid registration activates session, tracks count and ids, and works with CryptoManager`() {
        val vault = NoteSessionVault()
        val dek = CryptoManager.generateDek()
        val expectedSnapshot = dek.copyOf()
        try {
            vault.registerSession("note-1", dek)
            CryptoManager.wipe(dek)

            assertTrue(vault.hasActiveSession("note-1"))
            assertEquals(1, vault.activeSessionCount())
            assertEquals(setOf("note-1"), vault.activeNoteIds())

            val ciphertext = vault.withDek("note-1") { sessionDek ->
                assertArrayEquals(expectedSnapshot, sessionDek)
                CryptoManager.encryptTextWithDek("note-1", sessionDek, "Segredo protegido na sessão")
            }
            val decrypted = vault.withDek("note-1") { sessionDek ->
                CryptoManager.decryptTextWithDek("note-1", sessionDek, ciphertext)
            }
            assertEquals("Segredo protegido na sessão", decrypted)
        } finally {
            vault.invalidateAll()
            CryptoManager.wipe(dek, expectedSnapshot)
        }
    }

    @Test
    fun `querying and accessing nonexistent session behave safely without exposing keys`() {
        val vault = NoteSessionVault()
        assertFalse(vault.hasActiveSession("missing-note"))
        assertEquals(0, vault.activeSessionCount())
        assertTrue(vault.activeNoteIds().isEmpty())

        var lambdaCalled = false
        val optionalResult = vault.withDekIfActive("missing-note") {
            lambdaCalled = true
            "unexpected"
        }
        assertNull(optionalResult)
        assertFalse(lambdaCalled)

        try {
            vault.withDek("missing-note") {
                fail("Lambda não deve executar para sessão inexistente")
            }
            fail("Esperava NoteSessionClosedException")
        } catch (e: NoteSessionClosedException) {
            assertFalse(e.message.orEmpty().contains("missing-note"))
        }
    }

    @Test
    fun `defensive copy on input isolates vault from caller array mutation or wipe`() {
        val vault = NoteSessionVault()
        val callerDek = sampleDek(7)
        val expected = callerDek.copyOf()

        vault.registerSession("note-copy-in", callerDek)
        val internalRef = vault.inspectOwnedKeyBufferReferenceForTest("note-copy-in")
        assertNotNull(internalRef)
        assertNotSame(callerDek, internalRef)

        // Mutar e zerar o array externo do chamador não pode corromper a chave no cofre
        callerDek.fill(0x7F)
        CryptoManager.wipe(callerDek)

        vault.withDek("note-copy-in") { sessionDek ->
            assertArrayEquals(expected, sessionDek)
        }

        vault.invalidateAll()
        CryptoManager.wipe(expected)
    }

    @Test
    fun `defensive copy on output prevents caller from mutating vault internal array and wipes working copy`() {
        val vault = NoteSessionVault()
        val originalDek = sampleDek(11)
        val expected = originalDek.copyOf()

        vault.registerSession("note-copy-out", originalDek)
        CryptoManager.wipe(originalDek)

        val internalRef = vault.inspectOwnedKeyBufferReferenceForTest("note-copy-out")
        assertNotNull(internalRef)

        var escapedWorkingCopy: ByteArray? = null
        vault.withDek("note-copy-out") { sessionDek ->
            escapedWorkingCopy = sessionDek
            assertNotSame(internalRef, sessionDek)
            assertArrayEquals(expected, sessionDek)
            // Mesmo corrompendo o buffer recebido dentro da lambda, o cofre permanece íntegro
            sessionDek.fill(0x55)
        }

        // Após saída do withDek, a cópia temporária entregue ao chamador deve estar zerada
        assertNotNull(escapedWorkingCopy)
        assertTrue(escapedWorkingCopy!!.isAllZero())

        // E a chave interna do cofre continua intacta e funcional
        assertArrayEquals(expected, internalRef)
        vault.withDek("note-copy-out") { sessionDek ->
            assertArrayEquals(expected, sessionDek)
        }

        vault.invalidateAll()
        CryptoManager.wipe(expected)
    }

    @Test
    fun `working copy is still wiped when callback inside withDek throws an exception`() {
        val vault = NoteSessionVault()
        val dek = sampleDek(19)
        vault.registerSession("note-ex", dek)
        CryptoManager.wipe(dek)

        var leakedRef: ByteArray? = null
        try {
            vault.withDek("note-ex") { sessionDek ->
                leakedRef = sessionDek
                throw IllegalArgumentException("Falha simulada durante cifragem")
            }
            fail("Deveria propagar exceção da lambda")
        } catch (_: IllegalArgumentException) {
            // Esperado
        }

        assertNotNull(leakedRef)
        assertTrue(leakedRef!!.isAllZero())
        assertTrue(vault.hasActiveSession("note-ex"))
        vault.invalidateAll()
    }

    @Test
    fun `individual invalidation zeros internal key array and blocks further access`() {
        val vault = NoteSessionVault()
        val dek1 = sampleDek(1)
        val dek2 = sampleDek(2)
        val dek2Expected = dek2.copyOf()

        vault.registerSession("note-1", dek1)
        vault.registerSession("note-2", dek2)
        CryptoManager.wipe(dek1, dek2)

        val internalRef1 = vault.inspectOwnedKeyBufferReferenceForTest("note-1")!!
        val internalRef2 = vault.inspectOwnedKeyBufferReferenceForTest("note-2")!!
        assertFalse(internalRef1.isAllZero())

        assertTrue(vault.invalidateSession("note-1"))
        assertFalse(vault.invalidateSession("note-1")) // idempotente

        assertTrue(internalRef1.isAllZero())
        assertFalse(vault.hasActiveSession("note-1"))
        assertNull(vault.inspectOwnedKeyBufferReferenceForTest("note-1"))
        assertEquals(1, vault.activeSessionCount())
        assertEquals(setOf("note-2"), vault.activeNoteIds())

        // note-2 continua íntegra e ativa
        assertArrayEquals(dek2Expected, internalRef2)
        vault.withDek("note-2") { assertArrayEquals(dek2Expected, it) }

        try {
            vault.withDek("note-1") { fail("Não deveria acessar sessão invalidada") }
            fail("Esperava NoteSessionClosedException")
        } catch (_: NoteSessionClosedException) {
            // Esperado
        }
        assertNull(vault.withDekIfActive("note-1") { "nope" })

        vault.invalidateAll()
        CryptoManager.wipe(dek2Expected)
    }

    @Test
    fun `global invalidation zeros all internal buffers clears all sessions is idempotent and allows reuse`() {
        val vault = NoteSessionVault()
        val dekA = sampleDek(3)
        val dekB = sampleDek(4)
        val dekC = sampleDek(5)

        vault.registerSession("a", dekA)
        vault.registerSession("b", dekB)
        vault.registerSession("c", dekC)
        CryptoManager.wipe(dekA, dekB, dekC)

        val refA = vault.inspectOwnedKeyBufferReferenceForTest("a")!!
        val refB = vault.inspectOwnedKeyBufferReferenceForTest("b")!!
        val refC = vault.inspectOwnedKeyBufferReferenceForTest("c")!!

        val firstCleared = vault.invalidateAll()
        assertEquals(3, firstCleared)
        assertEquals(0, vault.activeSessionCount())
        assertTrue(vault.activeNoteIds().isEmpty())
        assertFalse(vault.hasActiveSession("a"))
        assertFalse(vault.hasActiveSession("b"))
        assertFalse(vault.hasActiveSession("c"))

        assertTrue(refA.isAllZero())
        assertTrue(refB.isAllZero())
        assertTrue(refC.isAllZero())

        // Idempotência da invalidação global repetida
        val secondCleared = vault.invalidateAll()
        assertEquals(0, secondCleared)
        assertEquals(0, vault.activeSessionCount())
        vault.close()
        assertEquals(0, vault.activeSessionCount())

        // Reuso limpo em sessão futura após bloqueio global
        val freshDek = sampleDek(99)
        val freshSnapshot = freshDek.copyOf()
        vault.registerSession("a", freshDek)
        CryptoManager.wipe(freshDek)
        assertTrue(vault.hasActiveSession("a"))
        assertEquals(1, vault.activeSessionCount())
        vault.withDek("a") { assertArrayEquals(freshSnapshot, it) }

        vault.invalidateAll()
        CryptoManager.wipe(freshSnapshot)
    }

    @Test
    fun `replacing key for same noteId zeros previous internal buffer and activates new key`() {
        val vault = NoteSessionVault()
        val firstDek = sampleDek(10)
        val secondDek = sampleDek(20)
        val secondExpected = secondDek.copyOf()

        vault.registerSession("note-replace", firstDek)
        val firstInternalRef = vault.inspectOwnedKeyBufferReferenceForTest("note-replace")!!
        CryptoManager.wipe(firstDek)

        vault.registerSession("note-replace", secondDek)
        val secondInternalRef = vault.inspectOwnedKeyBufferReferenceForTest("note-replace")!!
        CryptoManager.wipe(secondDek)

        assertNotSame(firstInternalRef, secondInternalRef)
        assertTrue(firstInternalRef.isAllZero())
        assertArrayEquals(secondExpected, secondInternalRef)
        assertEquals(1, vault.activeSessionCount())

        vault.withDek("note-replace") { assertArrayEquals(secondExpected, it) }

        vault.invalidateAll()
        CryptoManager.wipe(secondExpected)
    }

    @Test
    fun `invalid noteId invalid key size and unsupported crypto version are rejected`() {
        val vault = NoteSessionVault()
        val validDek = sampleDek(1)

        val invalidIds = listOf("", " ", "\t\n")
        for (badId in invalidIds) {
            try {
                vault.registerSession(badId, validDek)
                fail("Esperava InvalidCryptoInputException em registerSession para '$badId'")
            } catch (_: CryptoException.InvalidCryptoInputException) {
            }
            try {
                vault.hasActiveSession(badId)
                fail("Esperava InvalidCryptoInputException em hasActiveSession para '$badId'")
            } catch (_: CryptoException.InvalidCryptoInputException) {
            }
            try {
                vault.withDek(badId) { }
                fail("Esperava InvalidCryptoInputException em withDek para '$badId'")
            } catch (_: CryptoException.InvalidCryptoInputException) {
            }
            try {
                vault.withDekIfActive(badId) { }
                fail("Esperava InvalidCryptoInputException em withDekIfActive para '$badId'")
            } catch (_: CryptoException.InvalidCryptoInputException) {
            }
            try {
                vault.invalidateSession(badId)
                fail("Esperava InvalidCryptoInputException em invalidateSession para '$badId'")
            } catch (_: CryptoException.InvalidCryptoInputException) {
            }
        }

        val invalidKeySizes = listOf(0, 1, 16, 31, 33, 64)
        for (size in invalidKeySizes) {
            try {
                vault.registerSession("note-size-$size", ByteArray(size))
                fail("Esperava rejeição para DEK com $size bytes")
            } catch (_: CryptoException.InvalidCryptoInputException) {
            }
        }

        try {
            vault.registerSession("note-ver", validDek, cryptoVersion = 2)
            fail("Esperava UnsupportedCryptoVersionException")
        } catch (_: CryptoException.UnsupportedCryptoVersionException) {
        }

        assertEquals(0, vault.activeSessionCount())
        CryptoManager.wipe(validDek)
    }

    @Test
    fun `reentrant mutation inside withDek on same thread fails fast without deadlock`() {
        val vault = NoteSessionVault()
        val dek = sampleDek(8)
        vault.registerSession("note-reentrant", dek)
        CryptoManager.wipe(dek)

        vault.withDek("note-reentrant") {
            try {
                vault.invalidateAll()
                fail("Esperava IllegalStateException para invalidação reentrante no mesmo thread")
            } catch (_: IllegalStateException) {
            }
            try {
                vault.invalidateSession("note-reentrant")
                fail("Esperava IllegalStateException para invalidateSession reentrante no mesmo thread")
            } catch (_: IllegalStateException) {
            }
            try {
                vault.registerSession("note-other", sampleDek(9))
                fail("Esperava IllegalStateException para registerSession reentrante no mesmo thread")
            } catch (_: IllegalStateException) {
            }
        }

        assertTrue(vault.hasActiveSession("note-reentrant"))
        vault.invalidateAll()
    }

    @Test
    fun `concurrent registrations across multiple threads keep all sessions intact and isolated`() {
        val vault = NoteSessionVault()
        val threadCount = 12
        val startGate = CountDownLatch(1)
        val doneGate = CountDownLatch(threadCount)
        val pool = Executors.newFixedThreadPool(threadCount)
        val failures = Collections.synchronizedList(mutableListOf<Throwable>())
        val expectedKeys = (0 until threadCount).associate { i -> "note-$i" to sampleDek(i + 1) }

        try {
            for (i in 0 until threadCount) {
                val noteId = "note-$i"
                val keyCopy = expectedKeys.getValue(noteId).copyOf()
                pool.execute {
                    try {
                        startGate.await()
                        vault.registerSession(noteId, keyCopy)
                    } catch (t: Throwable) {
                        failures.add(t)
                    } finally {
                        CryptoManager.wipe(keyCopy)
                        doneGate.countDown()
                    }
                }
            }
            startGate.countDown()
            assertTrue("Timeout nas inscrições concorrentes", doneGate.await(5, TimeUnit.SECONDS))
            assertTrue("Falhas inesperadas: $failures", failures.isEmpty())
            assertEquals(threadCount, vault.activeSessionCount())

            for ((noteId, expected) in expectedKeys) {
                assertTrue(vault.hasActiveSession(noteId))
                vault.withDek(noteId) { sessionDek ->
                    assertArrayEquals(expected, sessionDek)
                }
            }
        } finally {
            pool.shutdownNow()
            vault.invalidateAll()
            expectedKeys.values.forEach { CryptoManager.wipe(it) }
        }
    }

    @Test
    fun `concurrent readers execute simultaneously inside withDek without blocking each other`() {
        val vault = NoteSessionVault()
        val dek = sampleDek(42)
        val expected = dek.copyOf()
        vault.registerSession("shared-read-note", dek)
        CryptoManager.wipe(dek)

        val readerCount = 8
        // CyclicBarrier dentro do withDek só completa se todos os leitores entrarem simultaneamente
        val insideReadBarrier = CyclicBarrier(readerCount)
        val doneGate = CountDownLatch(readerCount)
        val pool = Executors.newFixedThreadPool(readerCount)
        val failures = Collections.synchronizedList(mutableListOf<Throwable>())

        try {
            repeat(readerCount) {
                pool.execute {
                    try {
                        vault.withDek("shared-read-note") { sessionDek ->
                            assertArrayEquals(expected, sessionDek)
                            insideReadBarrier.await(5, TimeUnit.SECONDS)
                        }
                    } catch (t: Throwable) {
                        failures.add(t)
                    } finally {
                        doneGate.countDown()
                    }
                }
            }
            assertTrue("Timeout nas leituras simultâneas", doneGate.await(5, TimeUnit.SECONDS))
            assertTrue("Falhas inesperadas: $failures", failures.isEmpty())
        } finally {
            pool.shutdownNow()
            vault.invalidateAll()
            CryptoManager.wipe(expected)
        }
    }

    @Test
    fun `global invalidation waits for in-flight withDek, wipes keys, and blocks subsequent readers`() {
        val vault = NoteSessionVault()
        val dek = sampleDek(55)
        val expected = dek.copyOf()
        vault.registerSession("note-flight", dek)
        CryptoManager.wipe(dek)

        val internalRef = vault.inspectOwnedKeyBufferReferenceForTest("note-flight")!!

        val readerEntered = CountDownLatch(1)
        val releaseReader = CountDownLatch(1)
        val readerFinished = CountDownLatch(1)
        val readerObservedValidKey = AtomicBoolean(false)
        val readerWorkingCopyRef = AtomicReference<ByteArray?>(null)
        val readerError = AtomicReference<Throwable?>(null)

        val readerThread = Thread {
            try {
                vault.withDek("note-flight") { sessionDek ->
                    readerWorkingCopyRef.set(sessionDek)
                    readerObservedValidKey.set(sessionDek.contentEquals(expected))
                    readerEntered.countDown()
                    assertTrue(releaseReader.await(5, TimeUnit.SECONDS))
                }
            } catch (t: Throwable) {
                readerError.set(t)
            } finally {
                readerFinished.countDown()
            }
        }
        readerThread.start()
        assertTrue(readerEntered.await(5, TimeUnit.SECONDS))

        val invalidatorStarted = CountDownLatch(1)
        val invalidatorFinished = CountDownLatch(1)
        val invalidationCompleted = AtomicBoolean(false)
        val invalidatorError = AtomicReference<Throwable?>(null)

        val invalidatorThread = Thread {
            try {
                invalidatorStarted.countDown()
                vault.invalidateAll()
                invalidationCompleted.set(true)
            } catch (t: Throwable) {
                invalidatorError.set(t)
            } finally {
                invalidatorFinished.countDown()
            }
        }
        invalidatorThread.start()
        assertTrue(invalidatorStarted.await(5, TimeUnit.SECONDS))

        // Aguarda deterministicamente (sem Thread.sleep) até a thread de invalidação estacionar no writeLock
        while (invalidatorThread.state != Thread.State.WAITING &&
            invalidatorThread.state != Thread.State.TERMINATED
        ) {
            Thread.yield()
        }
        assertFalse(
            "invalidateAll não pode concluir enquanto withDek ainda está em execução",
            invalidationCompleted.get()
        )

        // Qualquer leitor posterior enfileirado após invalidateAll iniciar deve ser rejeitado após desbloqueio
        val lateReaderStarted = CountDownLatch(1)
        val lateReaderFinished = CountDownLatch(1)
        val lateReaderRejected = AtomicBoolean(false)
        val lateReaderEnteredLambda = AtomicBoolean(false)
        val lateReaderError = AtomicReference<Throwable?>(null)

        val lateReaderThread = Thread {
            try {
                lateReaderStarted.countDown()
                vault.withDek("note-flight") {
                    lateReaderEnteredLambda.set(true)
                }
            } catch (_: NoteSessionClosedException) {
                lateReaderRejected.set(true)
            } catch (t: Throwable) {
                lateReaderError.set(t)
            } finally {
                lateReaderFinished.countDown()
            }
        }
        lateReaderThread.start()
        assertTrue(lateReaderStarted.await(5, TimeUnit.SECONDS))
        while (lateReaderThread.state != Thread.State.WAITING &&
            lateReaderThread.state != Thread.State.TERMINATED
        ) {
            Thread.yield()
        }

        // Libera a operação em andamento -> workingCopy é zerado -> invalidateAll conclui -> lateReader falha
        releaseReader.countDown()

        assertTrue(readerFinished.await(5, TimeUnit.SECONDS))
        assertTrue(invalidatorFinished.await(5, TimeUnit.SECONDS))
        assertTrue(lateReaderFinished.await(5, TimeUnit.SECONDS))

        assertNull(readerError.get())
        assertNull(invalidatorError.get())
        assertNull(lateReaderError.get())
        assertTrue(readerObservedValidKey.get())
        assertTrue(invalidationCompleted.get())
        assertTrue(readerWorkingCopyRef.get()!!.isAllZero())
        assertTrue(internalRef.isAllZero())
        assertFalse(lateReaderEnteredLambda.get())
        assertTrue(lateReaderRejected.get())
        assertEquals(0, vault.activeSessionCount())

        CryptoManager.wipe(expected)
    }

    @Test
    fun `individual invalidation waits for active withDek on same noteId and rejects queued reader`() {
        val vault = NoteSessionVault()
        val dek = sampleDek(77)
        vault.registerSession("note-targeted", dek)
        CryptoManager.wipe(dek)

        val internalRef = vault.inspectOwnedKeyBufferReferenceForTest("note-targeted")!!
        val inWithDek = CountDownLatch(1)
        val releaseWithDek = CountDownLatch(1)
        val readerDone = CountDownLatch(1)
        val invStarted = CountDownLatch(1)
        val invDone = CountDownLatch(1)
        val invResult = AtomicBoolean(false)

        val reader = Thread {
            vault.withDek("note-targeted") {
                inWithDek.countDown()
                assertTrue(releaseWithDek.await(5, TimeUnit.SECONDS))
            }
            readerDone.countDown()
        }
        reader.start()
        assertTrue(inWithDek.await(5, TimeUnit.SECONDS))

        val invalidator = Thread {
            invStarted.countDown()
            invResult.set(vault.invalidateSession("note-targeted"))
            invDone.countDown()
        }
        invalidator.start()
        assertTrue(invStarted.await(5, TimeUnit.SECONDS))

        while (invalidator.state != Thread.State.WAITING &&
            invalidator.state != Thread.State.TERMINATED
        ) {
            Thread.yield()
        }
        assertFalse(invResult.get())

        val queuedReaderDone = CountDownLatch(1)
        val queuedReaderRejected = AtomicBoolean(false)
        val queuedReader = Thread {
            try {
                vault.withDek("note-targeted") {
                    fail("Leitor enfileirado após invalidateSession não pode acessar a chave")
                }
            } catch (_: NoteSessionClosedException) {
                queuedReaderRejected.set(true)
            } finally {
                queuedReaderDone.countDown()
            }
        }
        queuedReader.start()
        while (queuedReader.state != Thread.State.WAITING &&
            queuedReader.state != Thread.State.TERMINATED
        ) {
            Thread.yield()
        }

        releaseWithDek.countDown()
        assertTrue(readerDone.await(5, TimeUnit.SECONDS))
        assertTrue(invDone.await(5, TimeUnit.SECONDS))
        assertTrue(queuedReaderDone.await(5, TimeUnit.SECONDS))

        assertTrue(invResult.get())
        assertTrue(internalRef.isAllZero())
        assertTrue(queuedReaderRejected.get())
        assertFalse(vault.hasActiveSession("note-targeted"))
        assertEquals(0, vault.activeSessionCount())
    }
}
