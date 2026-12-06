package com.example.utils

import androidx.annotation.VisibleForTesting
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.withLock

/**
 * Exceção lançada quando se tenta usar uma sessão criptográfica inexistente ou já invalidada.
 * Não expõe `noteId` nem material de chave na mensagem.
 */
class NoteSessionClosedException(
    message: String = "Sessão criptográfica inexistente ou encerrada."
) : CryptoException(message, null)

/**
 * Cofre de sessão em memória (Etapa 2B.2a) responsável por manter e administrar as DEKs
 * (Data Encryption Keys) das notas temporariamente desbloqueadas durante uma sessão do processo.
 *
 * ### Propriedade de chaves e cópias defensivas
 * - **Entrada (`registerSession`):** valida `noteId`, `cryptoVersion` e tamanho de 256 bits
 *   ([CryptoConfig.AES_KEY_SIZE_BYTES]) da DEK recebida; cria imediatamente uma cópia defensiva
 *   própria (`dek.copyOf()`), assumindo posse exclusiva do buffer interno. Alterações ou limpeza
 *   posteriores no array original do chamador não afetam o cofre.
 * - **Uso (`withDek` / `withDekIfActive`):** nunca retorna o array interno ao chamador; fornece
 *   uma cópia defensiva temporária (`workingCopy = entry.dek.copyOf()`) apenas pelo tempo de
 *   execução da lambda e zera `workingCopy` deterministicamente em `finally` antes de devolver
 *   o controle e antes de liberar o bloqueio de leitura.
 * - **Substituição e invalidação (`invalidateSession` / `invalidateAll`):** antes de remover ou
 *   substituir uma entrada, marca a sessão como inativa e zera o `ByteArray` interno pertencente
 *   ao cofre via [CryptoManager.wipe].
 *
 * ### Concorrência e sincronização
 * - Utiliza [ReentrantReadWriteLock] em modo justo (`fair = true`):
 *   - Operações de leitura/consulta (`hasActiveSession`, `activeSessionCount`, `activeNoteIds`,
 *     `withDek`, `withDekIfActive`) adquirem o `readLock`, permitindo execuções concorrentes.
 *   - Operações mutáveis (`registerSession`, `invalidateSession`, `invalidateAll`) adquirem o
 *     `writeLock`.
 *   - Por conta da fila justa e da retenção do `readLock` durante toda a execução de `withDek`,
 *     uma chamada a `invalidateSession` ou `invalidateAll` aguarda a conclusão (e limpeza do
 *     buffer temporário) das operações já em curso e impede que qualquer nova operação iniciada
 *     após a solicitação de bloqueio leia a chave que está sendo invalidada.
 * - Tentativas de chamar `registerSession`, `invalidateSession` ou `invalidateAll` dentro de
 *   `withDek` no mesmo thread são rejeitadas imediatamente (fail-fast) para evitar deadlock
 *   de promoção de `readLock` para `writeLock`.
 *
 * ### Limitações de memória da JVM/Android
 * - Apenas arrays `ByteArray` mutáveis sob controle direto do cofre são zerados
 *   deterministicamente via [CryptoManager.wipe].
 * - A persistência transitória de `SecretKeySpec`, estado interno de `CipherSpi`, cópias criadas
 *   pelo runtime ART/JVM, compactação de heap/GC e eventuais artefatos de bibliotecas JCA não
 *   possuem apagamento físico garantido pela plataforma; a limpeza de buffers do cofre reduz a
 *   janela de exposição em memória, sem constituir garantia absoluta contra inspeção de processo.
 * - Nunca persiste DEKs nem armazena senhas de usuário, KEKs, `String` ou Base64 de chaves.
 */
class NoteSessionVault : AutoCloseable {

    private class SessionEntry(
        val dek: ByteArray,
        val cryptoVersion: Int,
        @Volatile var isActive: Boolean = true
    )

    private val lock = ReentrantReadWriteLock(true)
    private val readLock = lock.readLock()
    private val writeLock = lock.writeLock()
    private val sessions = HashMap<String, SessionEntry>()

    // Contador por thread para detectar tentativa reentrante de escrita/invalidação dentro de withDek.
    private val threadReadDepth = ThreadLocal.withInitial { 0 }

    /**
     * Registra uma DEK de 256 bits para [noteId] usando cópia defensiva própria.
     * Caso já exista sessão ativa para o mesmo [noteId], invalida e zera o array interno
     * anterior antes de registrar a nova chave.
     *
     * Apenas lê [dek]; o chamador mantém posse do array passado e é responsável por limpá-lo
     * caso não precise mais dele após o registro.
     */
    fun registerSession(
        noteId: String,
        dek: ByteArray,
        cryptoVersion: Int = CryptoConfig.CRYPTO_VERSION_V1
    ) {
        validateNoteId(noteId)
        validateCryptoVersion(cryptoVersion)
        validateDek(dek)
        requireNotInReadScope("registrar sessão")

        val ownedCopy = dek.copyOf()
        var registered = false
        try {
            writeLock.withLock {
                val previous = sessions[noteId]
                if (previous != null) {
                    previous.isActive = false
                    CryptoManager.wipe(previous.dek)
                }
                sessions[noteId] = SessionEntry(
                    dek = ownedCopy,
                    cryptoVersion = cryptoVersion,
                    isActive = true
                )
                registered = true
            }
        } finally {
            if (!registered) {
                CryptoManager.wipe(ownedCopy)
            }
        }
    }

    /**
     * Informa de forma segura se existe sessão ativa registrada para [noteId].
     */
    fun hasActiveSession(noteId: String): Boolean {
        validateNoteId(noteId)
        return readLock.withLock {
            sessions[noteId]?.isActive == true
        }
    }

    /**
     * Retorna a quantidade atual de sessões ativas, sem expor chaves ou identificadores.
     */
    fun activeSessionCount(): Int = readLock.withLock {
        sessions.values.count { it.isActive }
    }

    /**
     * Retorna um snapshot imutável dos identificadores com sessão ativa.
     */
    fun activeNoteIds(): Set<String> = readLock.withLock {
        sessions.entries
            .asSequence()
            .filter { it.value.isActive }
            .map { it.key }
            .toSet()
    }

    /**
     * Concede acesso controlado à DEK da nota [noteId] através de uma cópia defensiva temporária
     * válida somente durante a execução de [block]. O buffer temporário é zerado em `finally`
     * antes do retorno e antes da liberação do bloqueio de leitura.
     *
     * @throws NoteSessionClosedException se não houver sessão ativa para [noteId].
     */
    fun <T> withDek(noteId: String, block: (dek: ByteArray) -> T): T {
        validateNoteId(noteId)
        readLock.lock()
        val prevDepth = threadReadDepth.get() ?: 0
        threadReadDepth.set(prevDepth + 1)
        var workingCopy: ByteArray? = null
        try {
            val entry = sessions[noteId]
            if (entry == null || !entry.isActive) {
                throw NoteSessionClosedException()
            }
            workingCopy = entry.dek.copyOf()
            return block(workingCopy)
        } finally {
            CryptoManager.wipe(workingCopy)
            if (prevDepth == 0) {
                threadReadDepth.remove()
            } else {
                threadReadDepth.set(prevDepth)
            }
            readLock.unlock()
        }
    }

    /**
     * Variante não lançadora de [withDek]: executa [block] com cópia defensiva zerada ao final
     * apenas se houver sessão ativa para [noteId]; caso contrário retorna `null`.
     */
    fun <T> withDekIfActive(noteId: String, block: (dek: ByteArray) -> T): T? {
        validateNoteId(noteId)
        readLock.lock()
        val prevDepth = threadReadDepth.get() ?: 0
        threadReadDepth.set(prevDepth + 1)
        var workingCopy: ByteArray? = null
        try {
            val entry = sessions[noteId]
            if (entry == null || !entry.isActive) {
                return null
            }
            workingCopy = entry.dek.copyOf()
            return block(workingCopy)
        } finally {
            CryptoManager.wipe(workingCopy)
            if (prevDepth == 0) {
                threadReadDepth.remove()
            } else {
                threadReadDepth.set(prevDepth)
            }
            readLock.unlock()
        }
    }

    /**
     * Invalida a sessão específica de [noteId], zera o array de chave pertencente ao cofre
     * e remove a referência interna. Operação idempotente.
     *
     * @return `true` se havia sessão ativa removida; `false` caso já estivesse ausente/inativa.
     */
    fun invalidateSession(noteId: String): Boolean {
        validateNoteId(noteId)
        requireNotInReadScope("invalidar sessão")
        return writeLock.withLock {
            val entry = sessions.remove(noteId) ?: return@withLock false
            val wasActive = entry.isActive
            entry.isActive = false
            CryptoManager.wipe(entry.dek)
            wasActive
        }
    }

    /**
     * Bloqueio global idempotente:
     * 1. Bloqueia novos acessos às sessões enquanto aguarda operações `withDek` em curso.
     * 2. Marca todas as sessões como inativas.
     * 3. Zera deterministicamente os arrays internos sob controle do cofre via [CryptoManager.wipe].
     * 4. Libera todas as referências internas mantendo o cofre pronto para novas sessões futuras.
     *
     * @return quantidade de sessões que foram invalidadas nesta chamada.
     */
    fun invalidateAll(): Int {
        requireNotInReadScope("invalidar todas as sessões")
        return writeLock.withLock {
            var clearedCount = 0
            for (entry in sessions.values) {
                if (entry.isActive) {
                    clearedCount++
                }
                entry.isActive = false
                CryptoManager.wipe(entry.dek)
            }
            sessions.clear()
            clearedCount
        }
    }

    override fun close() {
        invalidateAll()
    }

    @VisibleForTesting
    internal fun inspectOwnedKeyBufferReferenceForTest(noteId: String): ByteArray? =
        readLock.withLock {
            sessions[noteId]?.dek
        }

    private fun validateNoteId(noteId: String) {
        if (noteId.isBlank()) {
            throw CryptoException.InvalidCryptoInputException(
                "Identificador da nota inválido para sessão criptográfica."
            )
        }
    }

    private fun validateCryptoVersion(cryptoVersion: Int) {
        if (cryptoVersion != CryptoConfig.CRYPTO_VERSION_V1) {
            throw CryptoException.UnsupportedCryptoVersionException()
        }
    }

    private fun validateDek(dek: ByteArray) {
        if (dek.size != CryptoConfig.AES_KEY_SIZE_BYTES) {
            throw CryptoException.InvalidCryptoInputException(
                "DEK deve possuir exatamente 256 bits (32 bytes)."
            )
        }
    }

    private fun requireNotInReadScope(action: String) {
        if ((threadReadDepth.get() ?: 0) > 0) {
            throw IllegalStateException(
                "Não é permitido $action dentro de withDek no mesmo thread."
            )
        }
    }
}
